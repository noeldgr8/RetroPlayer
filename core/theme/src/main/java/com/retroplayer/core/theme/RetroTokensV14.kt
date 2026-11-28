package com.retroplayer.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * v1.4 object tokens (design-tokens.json > v1_4.themes.*.object). Gradients are stored as
 * colour stops; :feature:player builds the Brushes. Values the token sheet leaves out (body
 * gradients, cap text, well and glass colours, widget ink) are derived from the listed ones.
 */

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/** Synth / Drum Machine: a step-sequencer panel with 16 caps, a dot-matrix display and knobs. */
@Immutable
data class SynthTokens(
    val isDark: Boolean,
    /** Panel gradient top to bottom (three stops). */
    val panel: List<Color>,
    /** The darker bottom lip under the panel. */
    val lip: Color,
    /** Cap colours per group of four: teal, coral, lilac, cream. */
    val caps: List<Color>,
    /** Unplayed caps (dim tints of the same four). */
    val capsDim: List<Color>,
    val ledOff: Color,
    val ledOn: Color,
    /** Halo round the chase LED, dp. */
    val halo: Float,
    /** Display background (LCD gradient in light, black in dark). */
    val display: List<Color>,
    val displayInk: Color,
    /** Dark: the display ink glows. */
    val displayGlow: Boolean,
    val displayFrame: Color,
    val labels: Color,
    val knobCap: Color,
    val knobPointer: Color,
    /** LEVEL follows the engine and has a teal pointer; ACCENT a coral one. */
    val levelPointer: Color,
    val accentPointer: Color,
    /** Ink on the cream PREV / NEXT caps and the teal START cap. */
    val capInk: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens

val SynthLightTokens = SynthTokens(
    isDark = false,
    panel = listOf(Color(0xFFF2EEE4), Color(0xFFEDE8DC), Color(0xFFE2DCCD)),
    lip = Color(0xFFC9C1AE),
    caps = listOf(Color(0xFF2BB3A8), Color(0xFFF2705E), Color(0xFFA68BDB), Color(0xFFF4EFE1)),
    capsDim = listOf(Color(0xFFB6DCD6), Color(0xFFF5C6BD), Color(0xFFD6CBEC), Color(0xFFE3DDCE)),
    ledOff = rgba(47, 47, 47, .28f),
    ledOn = Color.White,
    halo = 6f,
    display = listOf(Color(0xFFCDD5C1), Color(0xFFBEC7B1)),
    displayInk = Color(0xFF21281C),
    displayGlow = false,
    displayFrame = Color(0xFF2F2F2F),
    labels = Color(0xFF2F2F2F),
    knobCap = Color(0xFF202022),
    knobPointer = Color(0xFFF4EFE1),
    levelPointer = Color(0xFF2BB3A8),
    accentPointer = Color(0xFFF2705E),
    capInk = Color(0xFF2F2F2F),
    widgetInk = Color(0xFF1F1D1A),
    widgetInkVariant = Color(0xFF4A4740),
)

val SynthDarkTokens = SynthTokens(
    isDark = true,
    panel = listOf(Color(0xFF232326), Color(0xFF1C1C1E), Color(0xFF151517)),
    lip = Color(0xFF0B0B0C),
    caps = listOf(Color(0xFF22A094), Color(0xFFE0604F), Color(0xFF9479CC), Color(0xFFE6DECB)),
    capsDim = listOf(Color(0xFF1F3B38), Color(0xFF46302B), Color(0xFF342C45), Color(0xFF3A3732)),
    ledOff = rgba(255, 255, 255, .14f),
    ledOn = Color.White,
    halo = 16f,
    display = listOf(Color(0xFF07090A), Color(0xFF07090A)),
    displayInk = Color(0xFF6CF0DF),
    displayGlow = true,
    displayFrame = Color(0xFF000000),
    labels = Color(0xFFB9B6AE),
    knobCap = Color(0xFFE9E4D8),
    knobPointer = Color(0xFF1C1C1E),
    levelPointer = Color(0xFF22A094),
    accentPointer = Color(0xFFE0604F),
    capInk = Color(0xFF1C1C1E),
    widgetInk = Color(0xFFE5E2DA),
    widgetInkVariant = Color(0xFFC9C5BC),
)

/** Four screen shades, paper to ink, and an optional glow (backlit dark screens). */
@Immutable
data class PixelPalette(val paper: Color, val soft: Color, val mid: Color, val ink: Color, val glow: Color?) {
    val shades: List<Color> get() = listOf(paper, soft, mid, ink)
}

/** Pocket Game Handheld: a rounded slab with a pixel screen, cross pad and A / B buttons. */
@Immutable
data class HandheldTokens(
    val isDark: Boolean,
    /** Body gradients per light option (Cream, Sky, Tangerine); dark uses [smoke]. */
    val bodyCream: List<Color>,
    val bodySky: List<Color>,
    val bodyTangerine: List<Color>,
    val smoke: List<Color>,
    /** Faint internal lines seen through the smoked body (dark only). */
    val smokeLines: Color?,
    val facePlate: Color,
    val plateInk: Color,
    val screenLight: PixelPalette,
    val screenAmber: PixelPalette,
    val screenCyan: PixelPalette,
    /** Button colour (navy in light, translucent smoke in dark). */
    val buttons: Color,
    /** Light: white letters; dark: letters take the backlight colour. */
    val buttonInk: Color?,
    val pad: Color,
    val well: Color,
    val led: Color?,
    val cartridge: List<Color>,
    val cartLabel: Color,
    val cartInk: Color,
    /** Captions printed on the body. */
    val bodyInk: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens {
    fun body(o: ThemeOptions): List<Color> = if (isDark) smoke else when (o.handheldBody) {
        HandheldBody.Cream -> bodyCream
        HandheldBody.Sky -> bodySky
        HandheldBody.Tangerine -> bodyTangerine
    }

    fun screen(o: ThemeOptions): PixelPalette = if (!isDark) screenLight
    else if (o.handheldBacklight == Backlight.Cyan) screenCyan else screenAmber

    /** Backlight colour in dark (power LED, A glow, letters); red LED in light. */
    fun ledColor(o: ThemeOptions): Color = led ?: screen(o).ink
    fun letters(o: ThemeOptions): Color = buttonInk ?: screen(o).ink
}

private val PixelLight = PixelPalette(Color(0xFFDCEBD8), Color(0xFF8FB8A8), Color(0xFF3E5F6B), Color(0xFF1B2B34), null)
private val PixelAmber = PixelPalette(Color(0xFF1E0D00), Color(0xFF5A2B00), Color(0xFFB86A12), Color(0xFFFFD38A), rgba(255, 170, 60, .75f))
private val PixelCyan = PixelPalette(Color(0xFF00161C), Color(0xFF0B4D59), Color(0xFF2FAFC2), Color(0xFFBFF6FF), rgba(80, 220, 255, .75f))

val HandheldLightTokens = HandheldTokens(
    isDark = false,
    bodyCream = listOf(Color(0xFFF1EDE0), Color(0xFFE9E4D4), Color(0xFFD9D3C0)),
    bodySky = listOf(Color(0xFF9AD6EC), Color(0xFF7EC8E3), Color(0xFF63B2CF)),
    bodyTangerine = listOf(Color(0xFFF8B35C), Color(0xFFF49D37), Color(0xFFDD8624)),
    smoke = listOf(Color(0xFF3A3A42), Color(0xFF2A2A30)),
    smokeLines = null,
    facePlate = Color(0xFF3A3D45),
    plateInk = Color(0xFFE9E4D4),
    screenLight = PixelLight,
    screenAmber = PixelAmber,
    screenCyan = PixelCyan,
    buttons = Color(0xFF2F3A56),
    buttonInk = Color(0xFFE9E4D4),
    pad = Color(0xFF23252B),
    well = rgba(0, 0, 0, .12f),
    led = Color(0xFFE8455A),
    cartridge = listOf(Color(0xFF9A9CA3), Color(0xFF7E8088)),
    cartLabel = Color(0xFFF4F1E8),
    cartInk = Color(0xFF1C1C1A),
    bodyInk = Color(0xFF2F3A56),
    widgetInk = Color(0xFF1C1C1A),
    widgetInkVariant = Color(0xFF474640),
)

val HandheldDarkTokens = HandheldTokens(
    isDark = true,
    bodyCream = HandheldLightTokens.bodyCream,
    bodySky = HandheldLightTokens.bodySky,
    bodyTangerine = HandheldLightTokens.bodyTangerine,
    smoke = listOf(rgba(52, 52, 60, .95f), rgba(42, 42, 48, .95f), rgba(30, 30, 35, .95f)),
    smokeLines = rgba(255, 255, 255, .05f),
    facePlate = Color(0xFF0E0E11),
    plateInk = Color(0xFFC7C5CD),
    screenLight = PixelLight,
    screenAmber = PixelAmber,
    screenCyan = PixelCyan,
    buttons = rgba(70, 70, 80, .72f),
    buttonInk = null,
    pad = rgba(20, 20, 24, .9f),
    well = rgba(0, 0, 0, .35f),
    led = null,
    cartridge = listOf(Color(0xFF3A3A42), Color(0xFF26262C)),
    cartLabel = Color(0xFFE4E2E8),
    cartInk = Color(0xFF151518),
    bodyInk = Color(0xFFC7C5CD),
    widgetInk = Color(0xFFE4E2E8),
    widgetInkVariant = Color(0xFFC7C5CD),
)

/** Jukebox: a 1950s-style arched cabinet with neon, bubble tubes, a dome and title cards. */
@Immutable
data class JukeboxTokens(
    val isDark: Boolean,
    /** Cabinet gradient top to bottom (three stops). */
    val cabinet: List<Color>,
    val trim: Color,
    /** Chrome, left to right (four stops). */
    val chrome: List<Color>,
    /** Neon colours: three, each arc drifting through them. */
    val neon: List<Color>,
    /** Neon glow, dp. */
    val neonGlow: Float,
    val neonPausedOpacity: Float,
    val domeInterior: List<Color>,
    val strip: Color,
    val stripType: Color,
    val stripSub: Color,
    val cardRule: Color,
    val grille: Color,
    /** Glass of the bubble tubes. */
    val tubeGlass: Color,
    val record: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens

val JukeboxLightTokens = JukeboxTokens(
    isDark = false,
    cabinet = listOf(Color(0xFFFBF4EA), Color(0xFFF5EBDD), Color(0xFFE8DBC7)),
    trim = Color(0xFFD9C9B2),
    chrome = listOf(Color(0xFF9EA3AA), Color(0xFFFFFFFF), Color(0xFFB9BDC3), Color(0xFF8D9299)),
    neon = listOf(Color(0xFFE8455A), Color(0xFF6FD6B3), Color(0xFFF5D76E)),
    neonGlow = 10f,
    neonPausedOpacity = 0.5f,
    domeInterior = listOf(Color(0xFF3A2228), Color(0xFF1E1014)),
    strip = Color(0xFFFBF7EE),
    stripType = Color(0xFFB3262E),
    stripSub = Color(0xFF5A3A36),
    cardRule = Color(0xFFE8A0A5),
    grille = Color(0xFFC9CDD3),
    tubeGlass = rgba(255, 255, 255, .35f),
    record = Color(0xFF141414),
    widgetInk = Color(0xFF2A1A1E),
    widgetInkVariant = Color(0xFF5A4448),
)

val JukeboxDarkTokens = JukeboxTokens(
    isDark = true,
    cabinet = listOf(Color(0xFF3A1621), Color(0xFF2A0F17), Color(0xFF1E0A10)),
    trim = Color(0xFF4A1E2A),
    chrome = listOf(Color(0xFF6E737A), Color(0xFFE9ECEF), Color(0xFF9EA3AA), Color(0xFF5E636A)),
    neon = listOf(Color(0xFFFF4F8B), Color(0xFF4FE1FF), Color(0xFFFFC24F)),
    neonGlow = 22f,
    neonPausedOpacity = 0.38f,
    domeInterior = listOf(Color(0xFF2A1418), Color(0xFF0E0507)),
    strip = Color(0xFFEDE3D2),
    stripType = Color(0xFFB3262E),
    stripSub = Color(0xFF4A302C),
    cardRule = Color(0xFFD88C92),
    grille = Color(0xFF7E838A),
    tubeGlass = rgba(255, 255, 255, .12f),
    record = Color(0xFF0E0E0E),
    widgetInk = Color(0xFFF3E6E9),
    widgetInkVariant = Color(0xFFD9C2C7),
)
