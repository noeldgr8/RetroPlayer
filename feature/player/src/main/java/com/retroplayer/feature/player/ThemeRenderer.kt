package com.retroplayer.feature.player

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.retroplayer.core.theme.CassetteTokens
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlayerStyle
import com.retroplayer.core.theme.VinylTokens

/**
 * v1.2 theme contract, player side (DESIGN.md 15.0). One renderer per theme family; the
 * player screen, theme picker and share card only talk to this interface, so a new theme
 * plugs in without changing player logic. Widgets have their own contract in :widget.
 */
interface ThemeRenderer {
    /** Hero height / width, for fitting the hero into cards and previews. */
    val heroAspect: Float

    /** Where the frozen hero sits on the share cards (design units, 540 wide; 15.7). */
    val shareStory: HeroSlot get() = HeroSlot(40f, 160f, 460f)
    val sharePost: HeroSlot get() = HeroSlot(24f, 160f, 300f)

    /** Top of the Story card's info row (art + title + artist). */
    val shareStoryInfoY: Float get() = 640f

    /** The full player for one layout, including the theme's statuses (15.5). */
    @Composable
    fun Player(
        layout: PlayerLayout,
        state: PlayerUiState,
        actions: PlayerActions,
        motion: PlayerMotion,
        hinge: HingeBand?,
        thumbRight: Boolean,
    )

    /**
     * The hero object alone at [width]: live in the picker preview, frozen "playing" frame in
     * cards and share cards. [state] is null for sample previews (no track).
     */
    @Composable
    fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier)

    /** Height / width of the small picker-card thumbnail (v1.4 themes use a different part). */
    val thumbAspect: Float get() = heroAspect

    /** The picker-card thumbnail at [width]: the paused hero unless a theme picks another part. */
    @Composable
    fun Thumb(width: Dp, motion: PlayerMotion, modifier: Modifier) = Hero(null, width, playing = false, motion = motion, modifier = modifier)

    /**
     * Extra frozen parts some themes put on the share cards beside the hero (v1.3: the reel
     * deck's meters, the boombox EQ). [d] turns card design units into dp.
     */
    @Composable
    fun ShareExtras(state: PlayerUiState, story: Boolean, d: (Float) -> Dp) {}
}

/** x, y and width (and optionally height) of a hero on a share card, in card design units. */
data class HeroSlot(val x: Float, val y: Float, val width: Float, val height: Float? = null)

/** The registry. Families without a renderer yet are not offered in the picker. */
object ThemeRenderers {
    private val renderers: Map<PlayerStyle, ThemeRenderer> = mapOf(
        PlayerStyle.Vinyl to VinylRenderer,
        PlayerStyle.Cassette to CassetteRenderer,
        PlayerStyle.StudioScope to StudioScopeRenderer,
        PlayerStyle.HifiReceiver to HifiReceiverRenderer,
        PlayerStyle.PortableCd to PortableCdRenderer,
        PlayerStyle.ReelToReel to ReelToReelRenderer,
        PlayerStyle.Boombox to BoomboxRenderer,
        PlayerStyle.DesktopSkin to DesktopSkinRenderer,
        PlayerStyle.SynthDrum to SynthRenderer,
        PlayerStyle.PocketHandheld to HandheldRenderer,
        PlayerStyle.Jukebox to JukeboxRenderer,
        PlayerStyle.ValveRadio to RadioRenderer,
        PlayerStyle.MusicBox to MusicBoxRenderer,
    )

    fun of(style: PlayerStyle): ThemeRenderer = renderers[style] ?: VinylRenderer

    fun isReleased(style: PlayerStyle): Boolean = style in renderers

    val released: List<PlayerStyle> get() = PlayerStyle.entries.filter(::isReleased)
}

/** Vinyl and Cassette: the v1 / v1.1 layouts, unchanged. */
private abstract class ClassicRenderer : ThemeRenderer {
    @Composable
    override fun Player(
        layout: PlayerLayout,
        state: PlayerUiState,
        actions: PlayerActions,
        motion: PlayerMotion,
        hinge: HingeBand?,
        thumbRight: Boolean,
    ) = ClassicPlayer(layout, state, actions, motion, hinge, thumbRight)
}

private object VinylRenderer : ClassicRenderer() {
    override val heroAspect = 1f

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val retro = LocalRetroStyle.current
        val t = retro.tokens as? VinylTokens ?: return
        Turntable(
            t,
            art = state?.art,
            isPlaying = playing,
            animate = motion.animate,
            spin = motion.spin,
            look = state?.look ?: com.retroplayer.core.theme.ObjectLook.Default,
            labelColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
            modifier = modifier.width(width),
        )
    }
}

private object CassetteRenderer : ClassicRenderer() {
    override val heroAspect = 260f / 400f

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val t = LocalRetroStyle.current.tokens as? CassetteTokens ?: return
        CassettePlayer(
            t,
            progress = state?.progress ?: 0.35f,
            isPlaying = playing,
            animate = motion.animate,
            reels = motion.reels,
            look = state?.look ?: com.retroplayer.core.theme.ObjectLook.Default,
            songTitle = state?.title,
            modifier = modifier.width(width),
        )
    }
}
