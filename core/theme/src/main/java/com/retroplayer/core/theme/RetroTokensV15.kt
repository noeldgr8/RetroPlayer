package com.retroplayer.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * v1.5 retro themes (design-tokens.json > v1_5, DESIGN.md 18): Valve Radio and Music Box.
 * Gradients are kept as colour stops; the drawing code builds the Brushes.
 */

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/** Valve Radio: a 1940s-style arched table radio with a round dial, tuning eye and valves. */
@Immutable
data class RadioTokens(
    val isDark: Boolean,
    /** Cabinet wood, top to bottom (three stops), plus grain stripes. */
    val wood: List<Color>,
    val woodEdge: Color,
    val grain: Color,
    val grilleCloth: Color,
    val fret: Color,
    /** Dial face, centre to edge (one stop in light: flat ivory; three in dark: backlit amber). */
    val dialFace: List<Color>,
    /** Light: warm glow over the ivory face while playing. */
    val dialLitGlow: Color?,
    /** Black overlay on the dial when paused (dark: backlight dimmed). */
    val dialPausedOverlay: Float,
    val numerals: Color,
    val pointer: Color,
    /** Brass bezel, dark / light (drawn as a conic sweep). */
    val bezel: List<Color>,
    val bakelite: Color,
    val ivoryKey: List<Color>,
    val eye: Color,
    val valveGlow: Color,
    val plaque: Color,
    val plaqueInk: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens

val RadioLightTokens = RadioTokens(
    isDark = false,
    wood = listOf(Color(0xFFD39A5C), Color(0xFFC48A4E), Color(0xFFA9733C)),
    woodEdge = Color(0xFF8A5A2E),
    grain = rgba(110, 60, 20, .10f),
    grilleCloth = Color(0xFFD9CBB0),
    fret = Color(0xFFC48A4E),
    dialFace = listOf(Color(0xFFF4EAD2), Color(0xFFEADDBF)),
    dialLitGlow = rgba(255, 196, 110, .35f),
    dialPausedOverlay = 0f,
    numerals = Color(0xFF5B3A1E),
    pointer = Color(0xFF8A1E12),
    bezel = listOf(Color(0xFF8A6436), Color(0xFFE2C38E)),
    bakelite = Color(0xFF4A2C1A),
    ivoryKey = listOf(Color(0xFFFBF5E6), Color(0xFFEADFC6)),
    eye = Color(0xFF3FCB86),
    valveGlow = Color(0xFFFF8A3D),
    plaque = Color(0xFFF4EAD2),
    plaqueInk = Color(0xFF4A2C1A),
    widgetInk = Color(0xFF22140A),
    widgetInkVariant = Color(0xFF3E2414),
)

val RadioDarkTokens = RadioTokens(
    isDark = true,
    wood = listOf(Color(0xFF5A2C1E), Color(0xFF4A2318), Color(0xFF34160E)),
    woodEdge = Color(0xFF24100A),
    grain = rgba(0, 0, 0, .22f),
    grilleCloth = Color(0xFF3A2C22),
    fret = Color(0xFF4A2318),
    dialFace = listOf(Color(0xFFFFD08A), Color(0xFFFFB45C), Color(0xFFC9772A)),
    dialLitGlow = null,
    dialPausedOverlay = 0.45f,
    numerals = Color(0xFF3A1E06),
    pointer = Color(0xFF2A1200),
    bezel = listOf(Color(0xFF6A4A24), Color(0xFFD9B87E)),
    bakelite = Color(0xFF2E1A0E),
    ivoryKey = listOf(Color(0xFFEDE4CF), Color(0xFFD5C7A8)),
    eye = Color(0xFF6EE7A0),
    valveGlow = Color(0xFFFF8A3D),
    plaque = Color(0xFF2A1C14),
    plaqueInk = Color(0xFFFFCF8E),
    widgetInk = Color(0xFFFFCF8E),
    widgetInkVariant = Color(0xFFD7C3B5),
)

/** Music Box: a wind-up cylinder music box seen from above, lid folded back flat. */
@Immutable
data class MusicBoxTokens(
    val isDark: Boolean,
    val walnut: Color,
    val woodEdge: Color,
    val grain: Color,
    val velvet: Color,
    val piping: Color,
    /** Brass highlight, light, mid, dark. */
    val brass: List<Color>,
    /** Steel highlight, mid, dark. */
    val steel: List<Color>,
    val tuneCard: Color,
    val ink: Color,
    val inkSoft: Color,
    val toothLit: Color,
    val toothGlow: Color,
    /** Dark only: warm lamp glow over the mechanism. */
    val lampGlow: Color?,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens

val MusicBoxLightTokens = MusicBoxTokens(
    isDark = false,
    walnut = Color(0xFF8A5A36),
    woodEdge = Color(0xFF4E2E18),
    grain = rgba(40, 20, 8, .14f),
    velvet = Color(0xFF8E2433),
    piping = Color(0xFFD9B45A),
    brass = listOf(Color(0xFFF6DD94), Color(0xFFD9B060), Color(0xFF9A7430), Color(0xFF6A4E1C)),
    steel = listOf(Color(0xFFEEF1F4), Color(0xFFC3C9CF), Color(0xFF868D95)),
    tuneCard = Color(0xFFF3E9D2),
    ink = Color(0xFF3A2A1A),
    inkSoft = Color(0xFF6A5440),
    toothLit = Color(0xFFFFFFFF),
    toothGlow = rgba(255, 240, 200, .9f),
    lampGlow = null,
    widgetInk = Color(0xFF3A2A1A),
    widgetInkVariant = Color(0xFF6A5440),
)

val MusicBoxDarkTokens = MusicBoxTokens(
    isDark = true,
    walnut = Color(0xFF4A2E1C),
    woodEdge = Color(0xFF1A0E06),
    grain = rgba(0, 0, 0, .25f),
    velvet = Color(0xFF4A0F1C),
    piping = Color(0xFFC9A24C),
    brass = listOf(Color(0xFFFFE6A0), Color(0xFFE0B65A), Color(0xFF8A6424), Color(0xFF4A340C)),
    steel = listOf(Color(0xFFDDE2E6), Color(0xFFAEB4BA), Color(0xFF6E747A)),
    tuneCard = Color(0xFFE6D8B8),
    ink = Color(0xFF2A1E10),
    inkSoft = Color(0xFF5A4630),
    toothLit = Color(0xFFFFF4D6),
    toothGlow = rgba(255, 200, 120, .95f),
    lampGlow = rgba(255, 190, 110, .20f),
    widgetInk = Color(0xFF2A1E10),
    widgetInkVariant = Color(0xFF5A4630),
)
