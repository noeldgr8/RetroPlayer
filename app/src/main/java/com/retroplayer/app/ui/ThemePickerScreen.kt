package com.retroplayer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.retroplayer.app.R
import com.retroplayer.core.settings.LightDark
import com.retroplayer.core.theme.CdBody
import com.retroplayer.core.theme.SkinDisplay
import com.retroplayer.core.theme.DialGlow
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlayerStyle
import com.retroplayer.core.theme.RetroFonts
import com.retroplayer.core.theme.RetroStyle
import com.retroplayer.core.theme.RetroTheme
import com.retroplayer.core.theme.ScopeTrace
import com.retroplayer.core.theme.ThemeCollection
import com.retroplayer.core.theme.ThemeOptions
import com.retroplayer.feature.player.PlayerMotion
import com.retroplayer.feature.player.ThemeRenderers
import com.retroplayer.feature.player.rememberReelState
import com.retroplayer.feature.player.rememberSpinState

/**
 * v1.2 Themes picker (DESIGN.md 15.1): live preview, light / dark mode, themes grouped into
 * collections, and the selected theme's options. Everything is free: no locks, no purchases.
 */
@Composable
fun ThemePickerScreen(
    current: RetroTheme,
    lightDark: LightDark,
    options: ThemeOptions,
    tintFromArt: Boolean,
    animate: Boolean,
    onBack: () -> Unit,
    onPickFamily: (PlayerStyle) -> Unit,
    onLightDark: (LightDark) -> Unit,
    onOptions: (ThemeOptions) -> Unit,
    onTintFromArt: (Boolean) -> Unit,
) {
    val motion = PlayerMotion(rememberSpinState(), rememberReelState(), animate)
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { BackTopBar(stringResource(R.string.themes_title), onBack) }
                AllFreeBadge(Modifier.padding(end = 20.dp))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                PreviewCard(current, motion, Modifier.padding(horizontal = 16.dp))
                LightDarkRow(lightDark, onLightDark, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                for (collection in ThemeCollection.entries) {
                    CollectionSection(collection, current, options, onPickFamily)
                }
                OptionsCard(current.style, options, onOptions, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                SwitchRow(
                    stringResource(R.string.tint_from_art),
                    stringResource(R.string.tint_from_art_supporting),
                    checked = tintFromArt,
                    onChange = onTintFromArt,
                )
            }
        }
    }
}

@Composable
private fun AllFreeBadge(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.all_free),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.08.em,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** The selected theme's hero, playing (210 tall, corner 28, surfaceContainer). */
@Composable
private fun PreviewCard(theme: RetroTheme, motion: PlayerMotion, modifier: Modifier = Modifier) {
    val renderer = ThemeRenderers.of(theme.style)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(28.dp),
        modifier = modifier.fillMaxWidth().height(210.dp).clearAndSetSemantics { },
    ) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val width = heroWidth(maxWidth - 48.dp, 178.dp, renderer.heroAspect)
            renderer.Hero(null, width, playing = true, motion = motion, modifier = Modifier)
        }
    }
}

/** Largest width that fits [maxW] x [maxH] at [aspect] (height / width). */
private fun heroWidth(maxW: Dp, maxH: Dp, aspect: Float): Dp = min(maxW, maxH / aspect)

@Composable
private fun LightDarkRow(selected: LightDark, onChange: (LightDark) -> Unit, modifier: Modifier = Modifier) {
    val items = listOf(
        LightDark.FollowSystem to R.string.follow_system,
        LightDark.AlwaysLight to R.string.mode_light,
        LightDark.AlwaysDark to R.string.mode_dark,
    )
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        items.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(i, items.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.height(48.dp),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionSection(
    collection: ThemeCollection,
    current: RetroTheme,
    options: ThemeOptions,
    onPick: (PlayerStyle) -> Unit,
) {
    val released = collection.families.filter(ThemeRenderers::isReleased)
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(collection.nameRes),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Text(
            when {
                released.isEmpty() -> stringResource(R.string.collection_coming)
                released.size == collection.planned -> stringResource(R.string.collection_count_all, released.size)
                else -> stringResource(R.string.collection_count, released.size, collection.planned)
            },
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (released.isNotEmpty()) {
        Column(
            Modifier.padding(horizontal = 16.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (row in released.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (family in row) {
                        FamilyCard(
                            family = family,
                            variant = RetroTheme.of(family, current.isDark),
                            options = options,
                            selected = family == current.style,
                            onClick = { onPick(family) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    val upcoming = collection.upcoming
    if (upcoming.isNotEmpty()) {
        FlowRow(
            Modifier.padding(start = 16.dp, end = 16.dp, top = if (released.isEmpty()) 0.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (res in upcoming) UpcomingTag(stringResource(res))
        }
    }
}

/** Outline tag for a theme that ships in a later version. */
@Composable
private fun UpcomingTag(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/**
 * One theme family (150 tall, corner 20), filled with its own background and showing its
 * hero, paused. Selected: 3 dp ring in the current primary.
 */
@Composable
private fun FamilyCard(
    family: PlayerStyle,
    variant: RetroTheme,
    options: ThemeOptions,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = variant.colorScheme
    val renderer = ThemeRenderers.of(family)
    val retro = remember(variant, options) {
        RetroStyle(variant, variant.playerTokens, RetroFonts.displayFor(family), options)
    }
    val still = PlayerMotion(rememberSpinState(), rememberReelState(), animate = false)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.background,
        border = if (selected) {
            BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        modifier = modifier
            .height(150.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                val width = heroWidth(maxWidth, min(maxHeight, 100.dp), renderer.heroAspect)
                CompositionLocalProvider(LocalRetroStyle provides retro) {
                    MaterialTheme(colorScheme = scheme) {
                        renderer.Hero(null, width, playing = false, motion = still, modifier = Modifier)
                    }
                }
            }
            Text(
                stringResource(family.nameRes),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** Options for the selected theme only; nothing for themes without options. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionsCard(family: PlayerStyle, options: ThemeOptions, onChange: (ThemeOptions) -> Unit, modifier: Modifier = Modifier) {
    val (title, chips) = when (family) {
        PlayerStyle.StudioScope -> R.string.opt_trace_colour to listOf(
            OptionChip(R.string.opt_phosphor_green, options.scopeTrace == ScopeTrace.Green) { onChange(options.copy(scopeTrace = ScopeTrace.Green)) },
            OptionChip(R.string.opt_amber, options.scopeTrace == ScopeTrace.Amber) { onChange(options.copy(scopeTrace = ScopeTrace.Amber)) },
        )
        PlayerStyle.HifiReceiver -> R.string.opt_dial_glow to listOf(
            OptionChip(R.string.opt_blue_green, options.dialGlow == DialGlow.BlueGreen) { onChange(options.copy(dialGlow = DialGlow.BlueGreen)) },
            OptionChip(R.string.opt_warm_amber, options.dialGlow == DialGlow.Amber) { onChange(options.copy(dialGlow = DialGlow.Amber)) },
        )
        PlayerStyle.PortableCd -> R.string.opt_body_colour to listOf(
            OptionChip(R.string.opt_silver, options.cdBody == CdBody.Silver) { onChange(options.copy(cdBody = CdBody.Silver)) },
            OptionChip(R.string.opt_lilac, options.cdBody == CdBody.Lilac) { onChange(options.copy(cdBody = CdBody.Lilac)) },
            OptionChip(R.string.opt_mint, options.cdBody == CdBody.Mint) { onChange(options.copy(cdBody = CdBody.Mint)) },
        )
        PlayerStyle.DesktopSkin -> R.string.opt_display_colour to listOf(
            OptionChip(R.string.opt_green_cyan, options.skinDisplay == SkinDisplay.Default) { onChange(options.copy(skinDisplay = SkinDisplay.Default)) },
            OptionChip(R.string.opt_orange, options.skinDisplay == SkinDisplay.Orange) { onChange(options.copy(skinDisplay = SkinDisplay.Orange)) },
        )
        else -> return
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(top = 10.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (chip in chips) {
                    FilterChip(
                        selected = chip.selected,
                        onClick = chip.onClick,
                        label = { Text(stringResource(chip.label)) },
                        leadingIcon = if (chip.selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.heightIn(max = 18.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.height(36.dp),
                    )
                }
            }
        }
    }
}

private class OptionChip(val label: Int, val selected: Boolean, val onClick: () -> Unit)
