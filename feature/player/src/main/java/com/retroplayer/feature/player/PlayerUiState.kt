package com.retroplayer.feature.player

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.retroplayer.core.theme.ObjectLook
import com.retroplayer.core.theme.PlaybackStatus

/** What the player UI renders. Mapped from core:media's NowPlaying in :app. */
@Immutable
data class PlayerUiState(
    val title: String,
    val artist: String,
    val album: String,
    val sourceLabel: String,
    val art: ImageBitmap?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val canSeek: Boolean = true,
    val canPrevious: Boolean = true,
    val canNext: Boolean = true,
    /** EN-01 finish, shell and label for the current album. */
    val look: ObjectLook = ObjectLook.Default,
    /** EN-04 sleeve back fields; null rows are omitted. */
    val year: Int? = null,
    val trackNumber: Int? = null,
    /** v1.2: drives the hero statuses (15.5). Playing / Paused follow [isPlaying]. */
    val status: PlaybackStatus = if (isPlaying) PlaybackStatus.Playing else PlaybackStatus.Paused,
    /** Stable track id; seeds the Pseudo-Audio Engine. */
    val trackKey: String = "$title|$artist|$album",
    /** v1.3 Desktop Skin playlist: recent crate rows, newest first. */
    val playlist: List<PlaylistRow> = emptyList(),
) {
    /** Nothing playing or no access: the hero shows its idle look. */
    val isIdle: Boolean
        get() = status == PlaybackStatus.Idle || status == PlaybackStatus.PermissionMissing

    companion object {
        /** Placeholder state for the idle and permission-missing statuses. */
        fun empty(status: PlaybackStatus) = PlayerUiState(
            title = "", artist = "", album = "", sourceLabel = "", art = null,
            isPlaying = false, positionMs = 0, durationMs = 0,
            canSeek = false, canPrevious = false, canNext = false,
            status = status, trackKey = "",
        )
    }

    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    /** "{artist} · {album}" */
    val artistLine: String
        get() = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" · ")
}

/** One row of the Desktop Skin playlist (from the record crate). */
@Immutable
data class PlaylistRow(val title: String, val artist: String)

/** Motion state owned by a ViewModel so rotation survives fold / unfold. */
class PlayerMotion(
    val spin: SpinState,
    val reels: ReelState,
    /** False for reduced motion (system or in-app) or when the app is not visible. */
    val animate: Boolean,
)
