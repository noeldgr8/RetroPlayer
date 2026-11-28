package com.retroplayer.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * v1.2 and v1.3 Material 3 schemes (design-tokens.json > v1_2 / v1_3 .themes.*.m3). Listed roles are used as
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
