package com.retroplayer.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * v1.3 object tokens (design-tokens.json > v1_3.themes.*.object). Gradients are stored as
 * colour stops; :feature:player builds the Brushes. Values the token sheet leaves out (hubs,
 * counter drums, label ink, widget ink) are derived from the listed ones.
 */

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/** Reel-to-Reel Deck: brushed deck face, two spoked reels, counter, bat-handle switches. */
@Immutable
data class ReelTokens(
    val isDark: Boolean,
    /** Deck face gradient top to bottom (brushed lines drawn over it). */
    val deckFace: List<Color>,
    val brushing: Color,
    val deckFrame: Color,
    val flange: Color,
    val flangeRim: Color,
    /** Tape pack ring colours (alternating). */
    val pack: List<Color>,
    val tape: Color,
    /** Hub radial: highlight, body. */
    val hub: List<Color>,
    val roller: Color,
    val head: List<Color>,
    val meterFace: List<Color>,
    val meterInk: Color,
    val needle: Color,
    val switchPlate: List<Color>,
    val switchEdge: Color,
    /** Bat-handle lever metal: highlight, body. */
    val lever: List<Color>,
    val lamp: Color,
    val lampOff: Color,
    val counterDrum: Color,
    val counterInk: Color,
    val reelBox: List<Color>,
    val reelBoxInk: Color,
    /** Engraved labels on the deck and switch plate. */
    val label: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens

val ReelToReelLightTokens = ReelTokens(
    isDark = false,
    deckFace = listOf(Color(0xFFDCDCD9), Color(0xFFC6C6C2)),
    brushing = rgba(255, 255, 255, .22f),
    deckFrame = Color(0xFF1A1A1A),
    flange = Color(0xFFE4E6E9),
    flangeRim = Color(0xFFC9CDD2),
    pack = listOf(Color(0xFF7A4826), Color(0xFF6B3E1F)),
    tape = Color(0xFF6B3E1F),
    hub = listOf(Color(0xFFF6F7F8), Color(0xFFA9AEB5)),
    roller = Color(0xFFB9BDC2),
    head = listOf(Color(0xFF9EA3A9), Color(0xFF5E6268)),
    meterFace = listOf(Color(0xFFFFF8E2), Color(0xFFF3E9CC)),
    meterInk = Color(0xFF2A2622),
    needle = Color(0xFFB3261E),
    switchPlate = listOf(Color(0xFFF0F0EE), Color(0xFFC9C9C5)),
    switchEdge = Color(0xFF8E8E89),
    lever = listOf(Color(0xFFFFFFFF), Color(0xFF9EA3A9)),
    lamp = Color(0xFFD9531E),
    lampOff = Color(0xFF8E8E89),
    counterDrum = Color(0xFF1A1A1A),
    counterInk = Color(0xFFF2F2EE),
    reelBox = listOf(Color(0xFFE9DFC9), Color(0xFFD8CBB0)),
    reelBoxInk = Color(0xFF3A2E1C),
    label = Color(0xFF3A3A37),
    widgetInk = Color(0xFF1B1B1B),
    widgetInkVariant = Color(0xFF46474A),
)

val ReelToReelDarkTokens = ReelTokens(
    isDark = true,
    deckFace = listOf(Color(0xFF1C1C1C), Color(0xFF111111)),
    brushing = rgba(255, 255, 255, .045f),
    deckFrame = Color(0xFF8F8F8F),
    flange = Color(0xFF5A5C61),
    flangeRim = Color(0xFF4A4C51),
    pack = listOf(Color(0xFF573219), Color(0xFF4A2A14)),
    tape = Color(0xFF4A2A14),
    hub = listOf(Color(0xFF8D9095), Color(0xFF34363A)),
    roller = Color(0xFF6A6D72),
    head = listOf(Color(0xFF6A6D72), Color(0xFF2A2B2E)),
    meterFace = listOf(Color(0xFFFFD58A), Color(0xFFE3A445)),
    meterInk = Color(0xFF2A1A06),
    needle = Color(0xFF8E1810),
    switchPlate = listOf(Color(0xFF34353A), Color(0xFF1E1F22)),
    switchEdge = Color(0xFF050505),
    lever = listOf(Color(0xFFC9CBCF), Color(0xFF5A5C61)),
    lamp = Color(0xFFFFC56B),
    lampOff = Color(0xFF3A3326),
    counterDrum = Color(0xFF050505),
    counterInk = Color(0xFFFFDEA8),
    reelBox = listOf(Color(0xFF3A3226), Color(0xFF241E16)),
    reelBoxInk = Color(0xFFE9DFC9),
    label = Color(0xFFC8C6C2),
    widgetInk = Color(0xFFE6E4E0),
    widgetInkVariant = Color(0xFFC8C6C2),
)

/** Boombox: plastic body, chrome-rim speakers, cassette door, LED EQ, piano keys. */
@Immutable
data class BoomboxTokens(
    val isDark: Boolean,
    val body: List<Color>,
    val bodyEdge: Color,
    val handle: Color,
    /** Sweep gradient stops for the chrome speaker rim. */
    val speakerRim: List<Color>,
    /** Cone: outer, inner. */
    val cone: List<Color>,
    val grilleDot: Color,
    val door: List<Color>,
    val sticker: Color,
    val stickerInk: Color,
    val keyFace: List<Color>,
    val keyEdge: Color,
    val keyInk: Color,
    val eqPanel: Color,
    val eqGreen: Color,
    val eqYellow: Color,
    val eqRed: Color,
    val eqOff: Color,
    val eqLabel: Color,
    /** Used when the art is too dark or too grey to give an accent. */
    val fallbackAccent: Color,
    /** Dark variant: speaker rims glow in the accent on the beat. */
    val rimGlow: Boolean,
    /** The v1 cassette shown in the tape door (cl or cd). */
    val cassette: CassetteTokens,
    val label: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens

val BoomboxLightTokens = BoomboxTokens(
    isDark = false,
    body = listOf(Color(0xFFDADBDD), Color(0xFFB9BABD)),
    bodyEdge = Color(0xFFEEEFF1),
    handle = Color(0xFF9EA0A5),
    speakerRim = listOf(Color(0xFFF4F5F6), Color(0xFFA9ABAF), Color(0xFFE4E5E7), Color(0xFF9A9CA0), Color(0xFFF4F5F6)),
    cone = listOf(Color(0xFF45474B), Color(0xFF2C2D30)),
    grilleDot = rgba(0, 0, 0, .35f),
    door = listOf(Color(0xFFC5C6C9), Color(0xFFAEB0B4)),
    sticker = Color(0xFFFAFAF7),
    stickerInk = Color(0xFF1A1B1D),
    keyFace = listOf(Color(0xFFFBFBFC), Color(0xFFD9DADD)),
    keyEdge = Color(0xFF8E9095),
    keyInk = Color(0xFF26272A),
    eqPanel = Color(0xFF151618),
    eqGreen = Color(0xFF3DDC6E),
    eqYellow = Color(0xFFF5D547),
    eqRed = Color(0xFFFF4D3D),
    eqOff = rgba(255, 255, 255, .07f),
    eqLabel = rgba(255, 255, 255, .45f),
    fallbackAccent = Color(0xFFE03A3A),
    rimGlow = false,
    cassette = CassetteLightTokens,
    label = Color(0xFF45474B),
    widgetInk = Color(0xFF1A1B1D),
    widgetInkVariant = Color(0xFF45474B),
)

val BoomboxDarkTokens = BoomboxTokens(
    isDark = true,
    body = listOf(Color(0xFF1E1E1F), Color(0xFF0E0E0F)),
    bodyEdge = Color(0xFF5A5C61),
    handle = Color(0xFF5A5C61),
    speakerRim = listOf(Color(0xFF8D9095), Color(0xFF2A2B2E), Color(0xFFC9CBCF), Color(0xFF2A2B2E), Color(0xFF8D9095)),
    cone = listOf(Color(0xFF2A2B2E), Color(0xFF161719)),
    grilleDot = rgba(0, 0, 0, .55f),
    door = listOf(Color(0xFF232426), Color(0xFF141516)),
    sticker = Color(0xFFEDEDEA),
    stickerInk = Color(0xFF1A1B1D),
    keyFace = listOf(Color(0xFF3A3B3F), Color(0xFF222326)),
    keyEdge = Color(0xFF050506),
    keyInk = Color(0xFFE5E5E7),
    eqPanel = Color(0xFF060607),
    eqGreen = Color(0xFF3DDC6E),
    eqYellow = Color(0xFFF5D547),
    eqRed = Color(0xFFFF4D3D),
    eqOff = rgba(255, 255, 255, .07f),
    eqLabel = rgba(255, 255, 255, .45f),
    fallbackAccent = Color(0xFFE03A3A),
    rimGlow = true,
    cassette = CassetteDarkTokens,
    label = Color(0xFFC6C7CA),
    widgetInk = Color(0xFFE5E5E7),
    widgetInkVariant = Color(0xFFC6C7CA),
)

/** Desktop Player Skin: bevelled late-90s windows on a dotted desktop. */
@Immutable
data class SkinTokens(
    val isDark: Boolean,
    val chrome: Color,
    val bevelHi: Color,
    val bevelLo: Color,
    /** Title bar, left to right. */
    val titleBar: List<Color>,
    val titleInk: Color,
    val display: Color,
    val text: Color,
    val peak: Color,
    val textAmber: Color,
    val peakAmber: Color,
    val groove: Color,
    val panelInk: Color,
    val desktopDot: Color,
    /** Desktop behind the windows (the M3 background). */
    val desktop: Color,
    val widgetInk: Color,
    val widgetInkVariant: Color,
) : PlayerTokens {
    fun text(o: ThemeOptions) = if (o.skinDisplay == SkinDisplay.Orange) textAmber else text
    fun peak(o: ThemeOptions) = if (o.skinDisplay == SkinDisplay.Orange) peakAmber else peak
}

val DesktopSkinLightTokens = SkinTokens(
    isDark = false,
    chrome = Color(0xFFC0C0C0),
    bevelHi = Color(0xFFFFFFFF),
    bevelLo = Color(0xFF808080),
    titleBar = listOf(Color(0xFF0A246A), Color(0xFF3A6EA5)),
    titleInk = Color(0xFFFFFFFF),
    display = Color(0xFF000000),
    text = Color(0xFF00E060),
    peak = Color(0xFFB6FFD4),
    textAmber = Color(0xFFFF9F1C),
    peakAmber = Color(0xFFFFE0B0),
    groove = Color(0xFF808080),
    panelInk = Color(0xFF1A1A1A),
    desktopDot = rgba(0, 0, 0, .06f),
    desktop = Color(0xFFE4E6EA),
    widgetInk = Color(0xFF1A1C20),
    widgetInkVariant = Color(0xFF43474E),
)

val DesktopSkinDarkTokens = SkinTokens(
    isDark = true,
    chrome = Color(0xFF2B2E33),
    bevelHi = Color(0xFF4A4F57),
    bevelLo = Color(0xFF0F1114),
    titleBar = listOf(Color(0xFF1B1F2A), Color(0xFF2C3446)),
    titleInk = Color(0xFFE1E3E8),
    display = Color(0xFF000000),
    text = Color(0xFF4FE3FF),
    peak = Color(0xFFD6F8FF),
    textAmber = Color(0xFFFF9F1C),
    peakAmber = Color(0xFFFFE0B0),
    groove = Color(0xFF15171A),
    panelInk = Color(0xFFC2C6CE),
    desktopDot = rgba(255, 255, 255, .05f),
    desktop = Color(0xFF0F1114),
    widgetInk = Color(0xFFE1E3E8),
    widgetInkVariant = Color(0xFFC2C6CE),
)
