package com.retroplayer.core.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/**
 * Picker groups (v1.2, section 15.1). Everything is free; collections only group themes in
 * the picker and in release notes. [upcoming] lists not-yet-released themes shown as tags.
 */
enum class ThemeCollection(
    @StringRes val nameRes: Int,
    /** Total themes planned for the collection, released or not. */
    val planned: Int,
    @StringRes val upcoming: List<Int>,
) {
    Classics(R.string.collection_classics, 2, emptyList()),
    StudioHifi(R.string.collection_studio_hifi, 4, emptyList()),
    EightiesNineties(R.string.collection_80s_90s, 4, emptyList()),
    GoldenAge(
        R.string.collection_golden_age, 3,
        listOf(R.string.upcoming_valve_radio, R.string.upcoming_gramophone),
    );

    /** Released families in this collection, in picker order. */
    val families: List<PlayerStyle> get() = PlayerStyle.entries.filter { it.collection == this }
}

/** Studio Scope "Trace colour". */
enum class ScopeTrace { Green, Amber }

/** Hi-Fi Receiver "Dark dial glow". */
enum class DialGlow { BlueGreen, Amber }

/** Portable CD "Light body colour". */
enum class CdBody { Silver, Lilac, Mint }

/** Desktop Skin "Display colour" (v1.3): green (light) or cyan (dark) by default, or orange. */
enum class SkinDisplay { Default, Orange }

/** Pocket Handheld "Body colour" in light (v1.4). */
enum class HandheldBody { Cream, Sky, Tangerine }

/** Pocket Handheld "Backlight" in dark (v1.4). */
enum class Backlight { Amber, Cyan }

/** Per-theme options (15.1). Each persists on its own, whichever theme is selected. */
@Immutable
data class ThemeOptions(
    val scopeTrace: ScopeTrace = ScopeTrace.Green,
    val dialGlow: DialGlow = DialGlow.BlueGreen,
    val cdBody: CdBody = CdBody.Silver,
    val skinDisplay: SkinDisplay = SkinDisplay.Default,
    val handheldBody: HandheldBody = HandheldBody.Cream,
    val handheldBacklight: Backlight = Backlight.Amber,
)

/** How playback looks to the hero objects (15.0). */
enum class PlaybackStatus { Playing, Paused, Buffering, Idle, PermissionMissing }
