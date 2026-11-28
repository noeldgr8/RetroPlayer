package com.retroplayer.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * v1.2 object tokens (design-tokens.json > v1_2.themes.*.object). Gradients are stored as
 * colour stops; :feature:player builds the Brushes. Values the token sheet leaves out (screws,
 * knobs, widget ink) are derived from the listed ones so they sit in the same palette.
 */

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/** Studio Scope: CRT scope window plus a studio control panel. */
@Immutable
data class ScopeTokens(
    val isDark: Boolean,
    val case: Color,
    /** Panel gradient top to bottom (two equal stops for a flat panel). */
    val panel: List<Color>,
    val bezel: List<Color>,
    /** Screen radial centre, edge. */
    val screen: List<Color>,
    val grid: Color,
    val axis: Color,
    val trace: Color,
    val traceAmber: Color,
    /** Trace glow radius in dp; 0 for no glow. */
    val traceGlow: Float,
    val lamp: Color,
    val lampOff: Color,
    val lampOffInk: Color,
    val readout: Color,
    val readoutText: Color,
    val readoutTextAmber: Color,
    val buttonFace: List<Color>,
    val buttonEdge: Color,
    val buttonInk: Color,
    val label: Color,
    val artCard: Color,
    /** radial(at 35% 30%: light, dark) */
    val screw: List<Color>,
    /** Metal knob radial: highlight, body, rim. */
    val knob: List<Color>,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens {
    fun trace(o: ThemeOptions) = if (o.scopeTrace == ScopeTrace.Amber) traceAmber else trace
    fun readoutText(o: ThemeOptions) = if (o.scopeTrace == ScopeTrace.Amber) readoutTextAmber else readoutText
}

val StudioScopeLightTokens = ScopeTokens(
    isDark = false,
    case = Color(0xFFD9D6CF),
    panel = listOf(Color(0xFFEFEDE8), Color(0xFFEFEDE8)),
    bezel = listOf(Color(0xFFCFCBC3), Color(0xFFBDB8AE)),
    screen = listOf(Color(0xFFF1F8F3), Color(0xFFDCEBE1)),
    grid = rgba(31, 122, 77, .16f),
    axis = rgba(31, 122, 77, .32f),
    trace = Color(0xFF1F7A4D),
    traceAmber = Color(0xFFB86E00),
    traceGlow = 0f,
    lamp = Color(0xFFD6452E),
    lampOff = Color(0xFFD3CEC4),
    lampOffInk = Color(0xFF6E6A62),
    readout = Color(0xFF1A1D1B),
    readoutText = Color(0xFF7CFFB2),
    readoutTextAmber = Color(0xFFFFB547),
    buttonFace = listOf(Color(0xFFFBFAF7), Color(0xFFDEDAD2)),
    buttonEdge = Color(0xFFA8A49B),
    buttonInk = Color(0xFF2B2D2A),
    label = Color(0xFF5E5F58),
    artCard = Color(0xFFFFFDF7),
    screw = listOf(Color(0xFFFFFFFF), Color(0xFF9A968D)),
    knob = listOf(Color(0xFFFBFAF7), Color(0xFFCFCBC3), Color(0xFFA8A49B)),
    widgetInk = Color(0xFF2B2D2A),
    widgetInkVariant = Color(0xFF5E5F58),
)

val StudioScopeDarkTokens = ScopeTokens(
    isDark = true,
    case = Color(0xFF1E2022),
    panel = listOf(Color(0xFF2A2D30), Color(0xFF212325)),
    bezel = listOf(Color(0xFF2A2D30), Color(0xFF18191B)),
    screen = listOf(Color(0xFF0B1D14), Color(0xFF040B07)),
    grid = rgba(57, 255, 143, .10f),
    axis = rgba(57, 255, 143, .22f),
    trace = Color(0xFF39FF8F),
    traceAmber = Color(0xFFFFB547),
    traceGlow = 4f,
    lamp = Color(0xFFFF5A3D),
    lampOff = Color(0xFF3A2A27),
    lampOffInk = Color(0xFFB09089),
    readout = Color(0xFF040806),
    readoutText = Color(0xFF39FF8F),
    readoutTextAmber = Color(0xFFFFB547),
    buttonFace = listOf(Color(0xFF3B3E42), Color(0xFF2A2C2F)),
    buttonEdge = Color(0xFF0D0E0F),
    buttonInk = Color(0xFFE2E3DF),
    label = Color(0xFFA9ADA6),
    artCard = Color(0xFFE9E6DC),
    screw = listOf(Color(0xFF8E9297), Color(0xFF26282B)),
    knob = listOf(Color(0xFF6A6E73), Color(0xFF34373B), Color(0xFF1A1C1E)),
    widgetInk = Color(0xFFE2E3DF),
    widgetInkVariant = Color(0xFFA9ADA6),
)

/** Hi-Fi Receiver: wood-cased receiver with tuning dial and VU meters. */
@Immutable
data class HifiTokens(
    val isDark: Boolean,
    /** Brushed panel gradient top to bottom. */
    val panel: List<Color>,
    val brushing: Color,
    val wood: Color,
    val woodGrain: Color,
    val dialGlass: List<Color>,
    val dialGlassAmber: List<Color>,
    val dialTitle: Color,
    val dialTitleAmber: Color,
    val dialInk: Color,
    val dialInkAmber: Color,
    val needle: Color,
    val meterFace: List<Color>,
    val meterFaceAmber: List<Color>,
    val meterInk: Color,
    val meterInkAmber: Color,
    val meterRed: Color,
    /** Knob cap radial: highlight, body, rim. */
    val knob: List<Color>,
    val knurl: Color,
    val buttonFace: List<Color>,
    val buttonEdge: Color,
    val buttonInk: Color,
    val lamp: Color,
    val lampAmber: Color,
    /** Engraved-style labels on the panel. */
    val label: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens {
    private val amber get() = isDark
    private fun glow(o: ThemeOptions) = amber && o.dialGlow == DialGlow.Amber
    fun dialGlass(o: ThemeOptions) = if (glow(o)) dialGlassAmber else dialGlass
    fun dialTitle(o: ThemeOptions) = if (glow(o)) dialTitleAmber else dialTitle
    fun dialInk(o: ThemeOptions) = if (glow(o)) dialInkAmber else dialInk
    fun meterFace(o: ThemeOptions) = if (glow(o)) meterFaceAmber else meterFace
    fun meterInk(o: ThemeOptions) = if (glow(o)) meterInkAmber else meterInk
    fun lamp(o: ThemeOptions) = if (glow(o)) lampAmber else lamp
}

val HifiReceiverLightTokens = HifiTokens(
    isDark = false,
    panel = listOf(Color(0xFFDCDCD8), Color(0xFFC3C3BE)),
    brushing = rgba(255, 255, 255, .18f),
    wood = Color(0xFFB98552),
    woodGrain = rgba(90, 50, 20, .16f),
    dialGlass = listOf(Color(0xFFFFF8E4), Color(0xFFF1E3BD)),
    dialGlassAmber = listOf(Color(0xFFFFF8E4), Color(0xFFF1E3BD)),
    dialTitle = Color(0xFF3A2E1C),
    dialTitleAmber = Color(0xFF3A2E1C),
    dialInk = Color(0xFF5B4A2E),
    dialInkAmber = Color(0xFF5B4A2E),
    needle = Color(0xFFC8321E),
    meterFace = listOf(Color(0xFFFFF6DD), Color(0xFFF0E3BF)),
    meterFaceAmber = listOf(Color(0xFFFFF6DD), Color(0xFFF0E3BF)),
    meterInk = Color(0xFF3A2E1C),
    meterInkAmber = Color(0xFF3A2E1C),
    meterRed = Color(0xFFC8321E),
    knob = listOf(Color(0xFFF4F4F0), Color(0xFFA8A8A3), Color(0xFF7A7A75)),
    knurl = rgba(0, 0, 0, .18f),
    buttonFace = listOf(Color(0xFFF2F2EE), Color(0xFFC9C9C4)),
    buttonEdge = Color(0xFF8E8E89),
    buttonInk = Color(0xFF2E2E2B),
    lamp = Color(0xFFE0942B),
    lampAmber = Color(0xFFE0942B),
    label = Color(0xFF3F3F3B),
    widgetInk = Color(0xFF2A2A27),
    widgetInkVariant = Color(0xFF55554F),
)

val HifiReceiverDarkTokens = HifiTokens(
    isDark = true,
    panel = listOf(Color(0xFF222225), Color(0xFF131315)),
    brushing = rgba(255, 255, 255, .05f),
    wood = Color(0xFF5A3A22),
    woodGrain = rgba(0, 0, 0, .25f),
    dialGlass = listOf(Color(0xFF134641), Color(0xFF061614)),
    dialGlassAmber = listOf(Color(0xFF4A2E0A), Color(0xFF170C02)),
    dialTitle = Color(0xFF7FD8D0),
    dialTitleAmber = Color(0xFFFFC56B),
    dialInk = Color(0xFF7FD8D0),
    dialInkAmber = Color(0xFFFFC56B),
    needle = Color(0xFFFF4A2E),
    meterFace = listOf(Color(0xFF164B46), Color(0xFF071816)),
    meterFaceAmber = listOf(Color(0xFF4A2E0A), Color(0xFF170C02)),
    meterInk = Color(0xFF7FD8D0),
    meterInkAmber = Color(0xFFFFC56B),
    meterRed = Color(0xFFFF4A2E),
    knob = listOf(Color(0xFF6A6A70), Color(0xFF2E2E33), Color(0xFF151517)),
    knurl = rgba(255, 255, 255, .08f),
    buttonFace = listOf(Color(0xFF34343A), Color(0xFF202024)),
    buttonEdge = Color(0xFF050506),
    buttonInk = Color(0xFFD8D8DC),
    lamp = Color(0xFF7FD8D0),
    lampAmber = Color(0xFFFFC56B),
    label = Color(0xFFA9A9AE),
    widgetInk = Color(0xFFE4E2DF),
    widgetInkVariant = Color(0xFFA9A9AE),
)

/** Portable CD Player: round player under a lid, segmented LCD. */
@Immutable
data class CdTokens(
    val isDark: Boolean,
    /** Body radial stops (highlight, body, rim) per light-body option; dark uses [bodySmoke]. */
    val bodySilver: List<Color>,
    val bodyLilac: List<Color>,
    val bodyMint: List<Color>,
    val bodySmoke: List<Color>,
    val lcd: List<Color>,
    val segments: Color,
    val segmentGhost: Color,
    /** Segment glow radius in dp; 0 for none. */
    val segmentGlow: Float,
    /** Disc radial centre (hub area), edge. */
    val disc: List<Color>,
    val jewelCase: Color,
    val playRing: Color,
    val buttonInk: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens {
    fun body(o: ThemeOptions): List<Color> = when {
        isDark -> bodySmoke
        o.cdBody == CdBody.Lilac -> bodyLilac
        o.cdBody == CdBody.Mint -> bodyMint
        else -> bodySilver
    }
}

private val cdBodySilver = listOf(Color(0xFFEEF0F3), Color(0xFFC9CCD1), Color(0xFFA4A9B0))
private val cdBodyLilac = listOf(Color(0xF2F0E9FC), Color(0xF2CDBFEA), Color(0xF2AA98D4))
private val cdBodyMint = listOf(Color(0xF2E8F8F1), Color(0xF2BFE6D6), Color(0xF296CCB6))
private val cdBodySmoke = listOf(Color(0xFF464A54), Color(0xFF22242A), Color(0xFF121317))

val PortableCdLightTokens = CdTokens(
    isDark = false,
    bodySilver = cdBodySilver,
    bodyLilac = cdBodyLilac,
    bodyMint = cdBodyMint,
    bodySmoke = cdBodySmoke,
    lcd = listOf(Color(0xFFBCC9AD), Color(0xFFAEBC9F)),
    segments = Color(0xFF2B3326),
    segmentGhost = rgba(43, 51, 38, .10f),
    segmentGlow = 0f,
    disc = listOf(Color(0xFFF2F4F6), Color(0xFFD3D8DE)),
    jewelCase = rgba(255, 255, 255, .35f),
    playRing = Color(0xFF4458A6),
    buttonInk = Color(0xFF2B2F36),
    widgetInk = Color(0xFF1A1C20),
    widgetInkVariant = Color(0xFF44474E),
)

val PortableCdDarkTokens = CdTokens(
    isDark = true,
    bodySilver = cdBodySilver,
    bodyLilac = cdBodyLilac,
    bodyMint = cdBodyMint,
    bodySmoke = cdBodySmoke,
    lcd = listOf(Color(0xFF102236), Color(0xFF0A1622)),
    segments = Color(0xFF6FB7FF),
    segmentGhost = rgba(111, 183, 255, .08f),
    segmentGlow = 8f,
    disc = listOf(Color(0xFFF2F4F6), Color(0xFFD3D8DE)),
    jewelCase = rgba(255, 255, 255, .08f),
    playRing = Color(0xFF6FB7FF),
    buttonInk = Color(0xFFD9DCE3),
    widgetInk = Color(0xFFE3E2E9),
    widgetInkVariant = Color(0xFFC5C6D0),
)
