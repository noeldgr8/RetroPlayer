package com.retroplayer.core.theme

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily

/**
 * Every released theme variant (family x light/dark). [id] matches the design tokens and is
 * what gets persisted. Families, collections and options live in ThemeRegistry.kt.
 */
enum class RetroTheme(
    val id: String,
    val style: PlayerStyle,
    val isDark: Boolean,
    @StringRes val nameRes: Int,
) {
    VinylLight("vl", PlayerStyle.Vinyl, false, R.string.theme_vinyl_light),
    VinylDark("vd", PlayerStyle.Vinyl, true, R.string.theme_vinyl_dark),
    CassetteLight("cl", PlayerStyle.Cassette, false, R.string.theme_cassette_light),
    CassetteDark("cd", PlayerStyle.Cassette, true, R.string.theme_cassette_dark),
    StudioScopeLight("ssl", PlayerStyle.StudioScope, false, R.string.theme_studio_scope_light),
    StudioScopeDark("ssd", PlayerStyle.StudioScope, true, R.string.theme_studio_scope_dark),
    HifiReceiverLight("hfl", PlayerStyle.HifiReceiver, false, R.string.theme_hifi_receiver_light),
    HifiReceiverDark("hfd", PlayerStyle.HifiReceiver, true, R.string.theme_hifi_receiver_dark),
    PortableCdLight("cdl", PlayerStyle.PortableCd, false, R.string.theme_portable_cd_light),
    PortableCdDark("cdd", PlayerStyle.PortableCd, true, R.string.theme_portable_cd_dark),
    ReelToReelLight("rrl", PlayerStyle.ReelToReel, false, R.string.theme_reel_to_reel_light),
    ReelToReelDark("rrd", PlayerStyle.ReelToReel, true, R.string.theme_reel_to_reel_dark),
    BoomboxLight("bbl", PlayerStyle.Boombox, false, R.string.theme_boombox_light),
    BoomboxDark("bbd", PlayerStyle.Boombox, true, R.string.theme_boombox_dark),
    DesktopSkinLight("dsl", PlayerStyle.DesktopSkin, false, R.string.theme_desktop_skin_light),
    DesktopSkinDark("dsd", PlayerStyle.DesktopSkin, true, R.string.theme_desktop_skin_dark),
    SynthLight("sml", PlayerStyle.SynthDrum, false, R.string.theme_synth_light),
    SynthDark("smd", PlayerStyle.SynthDrum, true, R.string.theme_synth_dark),
    HandheldLight("hgl", PlayerStyle.PocketHandheld, false, R.string.theme_handheld_light),
    HandheldDark("hgd", PlayerStyle.PocketHandheld, true, R.string.theme_handheld_dark),
    JukeboxLight("jbl", PlayerStyle.Jukebox, false, R.string.theme_jukebox_light),
    JukeboxDark("jbd", PlayerStyle.Jukebox, true, R.string.theme_jukebox_dark),
    RadioLight("vrl", PlayerStyle.ValveRadio, false, R.string.theme_radio_light),
    RadioDark("vrd", PlayerStyle.ValveRadio, true, R.string.theme_radio_dark),
    MusicBoxLight("mbl", PlayerStyle.MusicBox, false, R.string.theme_music_box_light),
    MusicBoxDark("mbd", PlayerStyle.MusicBox, true, R.string.theme_music_box_dark);

    val colorScheme: ColorScheme
        get() = when (this) {
            VinylLight -> VinylLightScheme
            VinylDark -> VinylDarkScheme
            CassetteLight -> CassetteLightScheme
            CassetteDark -> CassetteDarkScheme
            StudioScopeLight -> StudioScopeLightScheme
            StudioScopeDark -> StudioScopeDarkScheme
            HifiReceiverLight -> HifiReceiverLightScheme
            HifiReceiverDark -> HifiReceiverDarkScheme
            PortableCdLight -> PortableCdLightScheme
            PortableCdDark -> PortableCdDarkScheme
            ReelToReelLight -> ReelToReelLightScheme
            ReelToReelDark -> ReelToReelDarkScheme
            BoomboxLight -> BoomboxLightScheme
            BoomboxDark -> BoomboxDarkScheme
            DesktopSkinLight -> DesktopSkinLightScheme
            DesktopSkinDark -> DesktopSkinDarkScheme
            SynthLight -> SynthLightScheme
            SynthDark -> SynthDarkScheme
            HandheldLight -> HandheldLightScheme
            HandheldDark -> HandheldDarkScheme
            JukeboxLight -> JukeboxLightScheme
            JukeboxDark -> JukeboxDarkScheme
            RadioLight -> RadioLightScheme
            RadioDark -> RadioDarkScheme
            MusicBoxLight -> MusicBoxLightScheme
            MusicBoxDark -> MusicBoxDarkScheme
        }

    /** The scheme with per-theme options applied (v1.4: the handheld's cyan backlight). */
    fun colorScheme(options: ThemeOptions): ColorScheme =
        if (this == HandheldDark && options.handheldBacklight == Backlight.Cyan) HandheldDarkCyanScheme else colorScheme

    val playerTokens: PlayerTokens
        get() = when (this) {
            VinylLight -> VinylLightTokens
            VinylDark -> VinylDarkTokens
            CassetteLight -> CassetteLightTokens
            CassetteDark -> CassetteDarkTokens
            StudioScopeLight -> StudioScopeLightTokens
            StudioScopeDark -> StudioScopeDarkTokens
            HifiReceiverLight -> HifiReceiverLightTokens
            HifiReceiverDark -> HifiReceiverDarkTokens
            PortableCdLight -> PortableCdLightTokens
            PortableCdDark -> PortableCdDarkTokens
            ReelToReelLight -> ReelToReelLightTokens
            ReelToReelDark -> ReelToReelDarkTokens
            BoomboxLight -> BoomboxLightTokens
            BoomboxDark -> BoomboxDarkTokens
            DesktopSkinLight -> DesktopSkinLightTokens
            DesktopSkinDark -> DesktopSkinDarkTokens
            SynthLight -> SynthLightTokens
            SynthDark -> SynthDarkTokens
            HandheldLight -> HandheldLightTokens
            HandheldDark -> HandheldDarkTokens
            JukeboxLight -> JukeboxLightTokens
            JukeboxDark -> JukeboxDarkTokens
            RadioLight -> RadioLightTokens
            RadioDark -> RadioDarkTokens
            MusicBoxLight -> MusicBoxLightTokens
            MusicBoxDark -> MusicBoxDarkTokens
        }

    /** Same style, light or dark variant. */
    fun withDark(dark: Boolean): RetroTheme = entries.first { it.style == style && it.isDark == dark }

    val collection: ThemeCollection get() = style.collection

    companion object {
        fun fromId(id: String?): RetroTheme = entries.firstOrNull { it.id == id } ?: VinylLight

        /** The light or dark variant of a family. */
        fun of(style: PlayerStyle, dark: Boolean): RetroTheme = entries.first { it.style == style && it.isDark == dark }
    }
}

/** Everything the player objects need beyond the Material colour scheme. */
@Immutable
data class RetroStyle(
    val theme: RetroTheme,
    val tokens: PlayerTokens,
    val displayFont: FontFamily,
    /** Per-theme options (trace colour, dial glow, CD body, skin display). */
    val options: ThemeOptions = ThemeOptions(),
) {
    val style: PlayerStyle get() = theme.style
    val isDark: Boolean get() = theme.isDark
}

val LocalRetroStyle = staticCompositionLocalOf {
    RetroStyle(RetroTheme.VinylLight, VinylLightTokens, RetroFonts.displayFor(PlayerStyle.Vinyl))
}

/**
 * App theme. Player tokens always come from [theme]; [dynamicChrome] (wallpaper colours) only
 * affects Material chrome. [accent] is an album-art colour (already extracted) used when
 * "Tint from album art" is on; contrast is re-checked in [withAccent].
 */
@Composable
fun RetroPlayerTheme(
    theme: RetroTheme,
    dynamicChrome: Boolean = false,
    accent: Color? = null,
    options: ThemeOptions = ThemeOptions(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = when {
        dynamicChrome && theme.isDark -> dynamicDarkColorScheme(context)
        dynamicChrome -> dynamicLightColorScheme(context)
        else -> theme.colorScheme(options)
    }
    val target = remember(base, accent) { if (accent != null) base.withAccent(accent) else base }
    val scheme = animateColorScheme(target)
    val retro = remember(theme, options) {
        RetroStyle(theme, theme.playerTokens, RetroFonts.displayFor(theme.style), options)
    }
    CompositionLocalProvider(LocalRetroStyle provides retro) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
private fun animC(target: Color): Color =
    animateColorAsState(target, tween(RetroMotion.THEME_CROSSFADE_MS), label = "scheme").value

/** Cross-fades every role used by the app over 350 ms. */
@Composable
private fun animateColorScheme(t: ColorScheme): ColorScheme = t.copy(
    primary = animC(t.primary),
    onPrimary = animC(t.onPrimary),
    primaryContainer = animC(t.primaryContainer),
    onPrimaryContainer = animC(t.onPrimaryContainer),
    secondary = animC(t.secondary),
    onSecondary = animC(t.onSecondary),
    secondaryContainer = animC(t.secondaryContainer),
    onSecondaryContainer = animC(t.onSecondaryContainer),
    tertiary = animC(t.tertiary),
    background = animC(t.background),
    onBackground = animC(t.onBackground),
    surface = animC(t.surface),
    onSurface = animC(t.onSurface),
    surfaceVariant = animC(t.surfaceVariant),
    onSurfaceVariant = animC(t.onSurfaceVariant),
    surfaceTint = animC(t.surfaceTint),
    outline = animC(t.outline),
    outlineVariant = animC(t.outlineVariant),
    surfaceContainerLowest = animC(t.surfaceContainerLowest),
    surfaceContainerLow = animC(t.surfaceContainerLow),
    surfaceContainer = animC(t.surfaceContainer),
    surfaceContainerHigh = animC(t.surfaceContainerHigh),
    surfaceContainerHighest = animC(t.surfaceContainerHighest),
)

/** Motion values from the design tokens. */
object RetroMotion {
    const val VINYL_REVOLUTION_MS = 1800
    const val TONEARM_MOVE_MS = 600
    const val TONEARM_REST_DEG = 0f
    const val TONEARM_PLAY_DEG = 22f
    const val PLATTER_SPIN_UP_MS = 800
    const val PLATTER_SPIN_DOWN_MS = 1000
    const val REEL_BASE_REVOLUTION_MS = 2400
    const val REEL_RATE_CONSTANT = 28f
    const val CASSETTE_START_MS = 500
    const val PLAY_BUTTON_MORPH_MS = 300
    const val THEME_CROSSFADE_MS = 350
    const val STYLE_SWAP_MS = 500
}
