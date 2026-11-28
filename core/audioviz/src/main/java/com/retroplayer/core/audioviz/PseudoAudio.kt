package com.retroplayer.core.audioviz

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import com.retroplayer.core.theme.PlaybackStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Shared Pseudo-Audio Engine (DESIGN.md 15.0). A smooth, music-like signal made on the phone.
 * It is never driven by real audio: the app reads no audio and requests no microphone or
 * capture permission. Seeded by the track, so the same song always looks the same.
 */
@Stable
interface PseudoAudio {
    /** 0..1, ramps 400 ms up on play and 800 ms down on pause. */
    val energy: State<Float>

    /** Signal clock in seconds. Stops while frozen (reduced motion, app not visible). */
    val time: State<Float>

    /** [points] samples of the waveform across 0..6π, each -1..1, scaled by energy. */
    fun waveform(points: Int, timeSec: Float = time.value): FloatArray

    /** [count] band levels (3..16), each 0..1. */
    fun bands(count: Int, timeSec: Float = time.value): FloatArray

    /** One band at constant [k]: 0.4 = left meter, 1.7 = right meter. */
    fun band(k: Float, timeSec: Float = time.value): Float

    /** 0..1 pulse at a 120 bpm feel. */
    fun beat(timeSec: Float = time.value): Float
}

/** The engine's maths at a fixed energy. Used directly for static frames (widgets, share cards). */
class PseudoSignal(val seed: Float, private val energyOf: () -> Float) {

    fun waveform(points: Int, t: Float): FloatArray {
        val e = energyOf()
        val s = seed
        return FloatArray(points) { i ->
            val u = (6 * PI * i / (points - 1).coerceAtLeast(1)).toFloat()
            val y = 0.55f * sin(u * (1 + 0.1f * s) + 1.9f * t + s) +
                0.28f * sin(2.3f * u - 2.7f * t + 2 * s) +
                0.17f * sin(4.1f * u + 4.1f * t + 3 * s)
            val envelope = 0.55f + 0.45f * sin(0.15f * u + 0.6f * t + s)
            (y * envelope * e).coerceIn(-1f, 1f)
        }
    }

    fun band(k: Float, t: Float): Float {
        val e = energyOf()
        val v = 0.55f + 0.25f * sin(t * (2.1f + k) + k) +
            0.15f * sin(t * (5.3f + 0.7f * k)) +
            0.08f * max(0f, cos(4 * PI.toFloat() * t))
        return (e * v).coerceIn(0f, 1f)
    }

    fun bands(count: Int, t: Float): FloatArray =
        FloatArray(count.coerceIn(3, 16)) { i -> band(i * 0.37f, t) }

    fun beat(t: Float): Float = max(0f, cos(2 * PI.toFloat() * 2 * t)).pow(6)

    companion object {
        /** Stable hash of the track id mapped to 1.0..5.0 (design-tokens v1_2.pseudoAudio.seedRange). */
        fun seedFor(trackKey: String?): Float {
            if (trackKey.isNullOrEmpty()) return 2.5f
            var h = 1125899906842597L
            for (c in trackKey) h = 31 * h + c.code
            val unit = ((h ushr 11) % 4001L).toFloat() / 4000f
            return 1f + 4f * unit
        }

        /** A frozen "playing" frame: full energy at a seed-dependent moment. */
        fun frozen(trackKey: String?, energy: Float = 1f) = PseudoSignal(seedFor(trackKey)) { energy }

        /** Time used for frozen frames, so each song freezes on its own shape. */
        fun frozenTime(trackKey: String?): Float = 1.3f + seedFor(trackKey) * 0.71f
    }
}

/** Energy targets per status (design-tokens v1_2.pseudoAudio). */
private fun targetEnergy(status: PlaybackStatus, pausedFloor: Float): Float = when (status) {
    PlaybackStatus.Playing -> 1f
    PlaybackStatus.Paused -> pausedFloor
    PlaybackStatus.Buffering -> BUFFERING_ENERGY
    PlaybackStatus.Idle, PlaybackStatus.PermissionMissing -> 0f
}

const val BUFFERING_ENERGY = 0.05f
const val ENERGY_RISE_MS = 400
const val ENERGY_FALL_MS = 800

private val EaseOut = CubicBezierEasing(0f, 0f, 0.2f, 1f)
private val EaseIn = CubicBezierEasing(0.4f, 0f, 1f, 1f)

/**
 * The engine for one player screen.
 *
 * @param trackKey stable track id (seed).
 * @param animate false for reduced motion or when the app is not visible: the clock stops and
 *   energy jumps straight to its target, so nothing moves continuously and no frames run.
 * @param pausedFloor energy while paused (Studio Scope uses 0.12 for its idle wave).
 */
@Composable
fun rememberPseudoAudio(
    trackKey: String?,
    status: PlaybackStatus,
    animate: Boolean,
    pausedFloor: Float = 0f,
): PseudoAudio {
    val energyAnim = remember { Animatable(targetEnergy(status, pausedFloor)) }
    val clock = remember(trackKey) { mutableFloatStateOf(PseudoSignal.frozenTime(trackKey)) }
    val seed = PseudoSignal.seedFor(trackKey)
    val engine = remember(trackKey) {
        object : PseudoAudio {
            private val signal = PseudoSignal(seed) { energyAnim.value }
            override val energy: State<Float> = energyAnim.asState()
            override val time: State<Float> = clock
            override fun waveform(points: Int, timeSec: Float) = signal.waveform(points, timeSec)
            override fun bands(count: Int, timeSec: Float) = signal.bands(count, timeSec)
            override fun band(k: Float, timeSec: Float) = signal.band(k, timeSec)
            override fun beat(timeSec: Float) = signal.beat(timeSec)
        }
    }

    val target = targetEnergy(status, pausedFloor)
    LaunchedEffect(target, animate) {
        if (!animate) {
            energyAnim.snapTo(target)
        } else {
            val rising = target > energyAnim.value
            energyAnim.animateTo(
                target,
                tween(if (rising) ENERGY_RISE_MS else ENERGY_FALL_MS, easing = if (rising) EaseOut else EaseIn),
            )
        }
    }

    // The clock only runs while animating; it pauses with the screen off / app in background
    // because the caller passes animate = false then.
    LaunchedEffect(trackKey, animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                if (last >= 0) clock.floatValue += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }
    return engine
}
