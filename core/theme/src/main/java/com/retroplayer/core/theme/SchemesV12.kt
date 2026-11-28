package com.retroplayer.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * v1.2 to v1.4 Material 3 schemes (design-tokens.json > v1_2 / v1_3 .themes.*.m3). Listed roles are used as
 * given; the rest are derived from them so chrome stays in the theme's palette: secondary and
 * tertiary follow primary, and the surface container ladder steps from surface toward
 * onSurface around the listed surfaceContainer.
 */
private fun retroScheme(
    dark: Boolean,
    primary: Long, onPrimary: Long, primaryContainer: Long, onPrimaryContainer: Long,
    background: Long, surface: Long, surfaceContainer: Long,
    onSurface: Long, onSurfaceVariant: Long, outline: Long, outlineVariant: Long,
): ColorScheme {
    val p = Color(primary)
    val s = Color(surface)
    val sc = Color(surfaceContainer)
    val on = Color(onSurface)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = p,
        onPrimary = Color(onPrimary),
        primaryContainer = Color(primaryContainer),
        onPrimaryContainer = Color(onPrimaryContainer),
        inversePrimary = Color(primaryContainer),
        secondary = lerp(p, on, 0.35f),
        onSecondary = Color(onPrimary),
        secondaryContainer = lerp(Color(primaryContainer), sc, 0.45f),
        onSecondaryContainer = Color(onPrimaryContainer),
        tertiary = lerp(p, on, 0.2f),
        onTertiary = Color(onPrimary),
        tertiaryContainer = Color(primaryContainer),
        onTertiaryContainer = Color(onPrimaryContainer),
        background = Color(background),
        onBackground = on,
        surface = s,
        onSurface = on,
        surfaceVariant = sc,
        onSurfaceVariant = Color(onSurfaceVariant),
        surfaceTint = p,
        inverseSurface = on,
        inverseOnSurface = s,
        outline = Color(outline),
        outlineVariant = Color(outlineVariant),
        surfaceBright = if (dark) lerp(sc, on, 0.08f) else s,
        surfaceDim = if (dark) Color(background) else lerp(sc, on, 0.06f),
        surfaceContainerLowest = if (dark) Color(background) else Color.White,
        surfaceContainerLow = lerp(s, sc, 0.5f),
        surfaceContainer = sc,
        surfaceContainerHigh = lerp(sc, on, if (dark) 0.06f else 0.05f),
        surfaceContainerHighest = lerp(sc, on, if (dark) 0.11f else 0.09f),
    )
}

internal val StudioScopeLightScheme = retroScheme(
    false, 0xFF1B6B43, 0xFFFFFFFF, 0xFFC9EBD6, 0xFF00210F,
    0xFFECEAE4, 0xFFF7F6F2, 0xFFE3E1DA, 0xFF1B1C1A, 0xFF45483F, 0xFF75786F, 0xFFC5C7BE,
)

internal val StudioScopeDarkScheme = retroScheme(
    true, 0xFF39FF8F, 0xFF003919, 0xFF0F5132, 0xFFB6F5CC,
    0xFF121413, 0xFF1A1C1B, 0xFF232624, 0xFFE2E3DF, 0xFFC3C8C0, 0xFF8D928A, 0xFF424842,
)

internal val HifiReceiverLightScheme = retroScheme(
    false, 0xFFA3341F, 0xFFFFFFFF, 0xFFFFDAD1, 0xFF3D0600,
    0xFFF3F0EA, 0xFFFBF8F3, 0xFFECE7DF, 0xFF1D1B18, 0xFF4B463F, 0xFF7C766E, 0xFFCDC6BC,
)

internal val HifiReceiverDarkScheme = retroScheme(
    true, 0xFF7FD8D0, 0xFF003733, 0xFF0E4F4A, 0xFFA6F2EA,
    0xFF101112, 0xFF18191B, 0xFF212326, 0xFFE4E2DF, 0xFFC6C4C0, 0xFF8F8D89, 0xFF45474A,
)

internal val PortableCdLightScheme = retroScheme(
    false, 0xFF4458A6, 0xFFFFFFFF, 0xFFDCE1FF, 0xFF00164E,
    0xFFEEF0F3, 0xFFF8F9FB, 0xFFE4E7EC, 0xFF1A1C20, 0xFF44474E, 0xFF757780, 0xFFC5C6D0,
)

internal val PortableCdDarkScheme = retroScheme(
    true, 0xFF6FB7FF, 0xFF00315B, 0xFF004880, 0xFFD2E4FF,
    0xFF0E0F13, 0xFF16181D, 0xFF1F2128, 0xFFE3E2E9, 0xFFC5C6D0, 0xFF8F909A, 0xFF45464F,
)

// v1.3 (design-tokens.json > v1_3.themes.*.m3)

internal val ReelToReelLightScheme = retroScheme(
    false, 0xFF7A4520, 0xFFFFFFFF, 0xFFFFDCC4, 0xFF2E1500,
    0xFFEEEEEC, 0xFFF7F7F5, 0xFFE4E4E1, 0xFF1B1B1B, 0xFF46474A, 0xFF76777A, 0xFFC6C6C3,
)

internal val ReelToReelDarkScheme = retroScheme(
    true, 0xFFFFC56B, 0xFF422C00, 0xFF5E4100, 0xFFFFDEA8,
    0xFF0E0E0E, 0xFF171717, 0xFF1F1F1F, 0xFFE6E4E0, 0xFFC8C6C2, 0xFF919090, 0xFF474746,
)

internal val BoomboxLightScheme = retroScheme(
    false, 0xFFB42A2A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF410002,
    0xFFEDEDEE, 0xFFF8F8F9, 0xFFE2E3E5, 0xFF1A1B1D, 0xFF45474B, 0xFF76777B, 0xFFC6C7CA,
)

internal val BoomboxDarkScheme = retroScheme(
    true, 0xFFFF7A72, 0xFF5C0005, 0xFF8C1D18, 0xFFFFDAD6,
    0xFF0C0C0D, 0xFF151516, 0xFF1D1E20, 0xFFE5E5E7, 0xFFC6C7CA, 0xFF909194, 0xFF45474B,
)

internal val DesktopSkinLightScheme = retroScheme(
    false, 0xFF0A246A, 0xFFFFFFFF, 0xFFD6E2FF, 0xFF001A43,
    0xFFE4E6EA, 0xFFF1F2F5, 0xFFDADDE2, 0xFF1A1C20, 0xFF43474E, 0xFF74777F, 0xFFC3C6CE,
)

internal val DesktopSkinDarkScheme = retroScheme(
    true, 0xFF4FE3FF, 0xFF00363F, 0xFF004E5A, 0xFFA7EEFF,
    0xFF0F1114, 0xFF171A1E, 0xFF20242A, 0xFFE1E3E8, 0xFFC2C6CE, 0xFF8B9098, 0xFF43474E,
)

// v1.4 (design-tokens.json > v1_4.themes.*.m3)

internal val SynthLightScheme = retroScheme(
    false, 0xFF006A62, 0xFFFFFFFF, 0xFF9EF2E4, 0xFF00201D,
    0xFFF3F0E8, 0xFFFBF9F4, 0xFFE9E5DB, 0xFF1F1D1A, 0xFF4A4740, 0xFF7B776E, 0xFFCCC6BA,
)

internal val SynthDarkScheme = retroScheme(
    true, 0xFF5FDBCB, 0xFF003731, 0xFF005048, 0xFF9EF2E4,
    0xFF0E0E10, 0xFF161618, 0xFF1F1F22, 0xFFE5E2DA, 0xFFC9C5BC, 0xFF939088, 0xFF48463F,
)

internal val HandheldLightScheme = retroScheme(
    false, 0xFF2F5F6B, 0xFFFFFFFF, 0xFFC9E9E0, 0xFF06201B,
    0xFFF2F0EA, 0xFFFAF9F5, 0xFFE6E3DB, 0xFF1C1C1A, 0xFF474640, 0xFF78776F, 0xFFC9C6BC,
)

internal val HandheldDarkScheme = retroScheme(
    true, 0xFFFFB347, 0xFF462A00, 0xFF653F00, 0xFFFFDDB3,
    0xFF0D0D10, 0xFF151518, 0xFF1E1E23, 0xFFE4E2E8, 0xFFC7C5CD, 0xFF918F97, 0xFF46454C,
)

/** Handheld dark with the cyan backlight option (m3Cyan). */
internal val HandheldDarkCyanScheme = retroScheme(
    true, 0xFF5FE6FF, 0xFF00343D, 0xFF004D5A, 0xFFAEF1FF,
    0xFF0D0D10, 0xFF151518, 0xFF1E1E23, 0xFFE4E2E8, 0xFFC7C5CD, 0xFF918F97, 0xFF46454C,
)

internal val JukeboxLightScheme = retroScheme(
    false, 0xFFB3262E, 0xFFFFFFFF, 0xFFFFDAD9, 0xFF410008,
    0xFFFAF4EC, 0xFFFFFBF6, 0xFFF1E7DC, 0xFF2A1A1E, 0xFF5A4448, 0xFF8C7276, 0xFFDEC0C3,
)

internal val JukeboxDarkScheme = retroScheme(
    true, 0xFFFF7FA8, 0xFF5E0B2A, 0xFF7E1D3F, 0xFFFFD9E3,
    0xFF14070B, 0xFF1C0B10, 0xFF2A1419, 0xFFF3E6E9, 0xFFD9C2C7, 0xFFA38B90, 0xFF574146,
)

// v1.5 (design-tokens.json > v1_5.themes.*.m3)

internal val RadioLightScheme = retroScheme(
    false, 0xFF8A4E1C, 0xFFFFFFFF, 0xFFFFDCC2, 0xFF2E1500,
    0xFFF6EFE4, 0xFFFFF8F1, 0xFFEDE3D5, 0xFF22190F, 0xFF51443A, 0xFF84746A, 0xFFD6C4B6,
)

internal val RadioDarkScheme = retroScheme(
    true, 0xFFFFB45C, 0xFF482900, 0xFF673D00, 0xFFFFDDB9,
    0xFF120A07, 0xFF1B110D, 0xFF251914, 0xFFEFE0D6, 0xFFD7C3B5, 0xFFA08D80, 0xFF52443A,
)

internal val MusicBoxLightScheme = retroScheme(
    false, 0xFF8E2433, 0xFFFFFFFF, 0xFFFFDADB, 0xFF3F0010,
    0xFFF4ECE2, 0xFFFBF5EE, 0xFFECE0D6, 0xFF231A17, 0xFF53433F, 0xFF85736E, 0xFFD8C2BE,
)

internal val MusicBoxDarkScheme = retroScheme(
    true, 0xFFFFB3B5, 0xFF561D24, 0xFF73333A, 0xFFFFDADB,
    0xFF140C0A, 0xFF1C1310, 0xFF2A1D1A, 0xFFF0DEDA, 0xFFD8C2BE, 0xFFA08C88, 0xFF53433F,
)
