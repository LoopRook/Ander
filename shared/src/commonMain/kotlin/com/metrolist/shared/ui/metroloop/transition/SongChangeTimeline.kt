// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import kotlin.math.roundToInt

/** How long a skip waits for the incoming picture before revealing it; the old cover stays whole meanwhile. */
internal const val SONG_CHANGE_ART_WAIT_MAX_MS = 800

/** Frames drawn at progress 0 after the picture is ready, warming the compiled shader and cover textures before motion. */
internal const val SONG_CHANGE_WARM_FRAMES = 2

/** Crossfade progress at which the title contrast follows the incoming cover. */
internal const val SONG_CHANGE_VISIBLE_PROGRESS = 0.5f

/** One step of a wall-clock driver. */
internal sealed interface DriverStep {
    data class WaitForArt(
        val maxMs: Int,
    ) : DriverStep

    data class Tween(
        val toProgress: Float,
        val durationMs: Int,
    ) : DriverStep
}

/**
 * Progress of a song-change effect at [elapsedMs]. Progress is linear in time; the easing lives in the shader. The
 * session starts when the incoming picture is ready (at most [SONG_CHANGE_ART_WAIT_MAX_MS]); while waiting the progress
 * is 0, so the old cover stays whole.
 */
internal fun songChangeProgress(
    elapsedMs: Int,
    artReadyMs: Int,
    effect: SongChangeEffect,
    maxArtWaitMs: Int = SONG_CHANGE_ART_WAIT_MAX_MS,
): Float {
    val wait = artReadyMs.coerceIn(0, maxArtWaitMs)
    val elapsed = elapsedMs.coerceAtLeast(0)
    if (elapsed <= wait) return 0f
    return ((elapsed - wait).toFloat() / effect.durationMs.toFloat()).coerceIn(0f, 1f)
}

/**
 * Steps that take a shader session from [fromProgress] to the end. Both manual and automatic changes wait for the new
 * picture before revealing it, then run the effect's own duration. Crossfade/Automix follows the mix instead.
 */
internal fun planDriverSteps(
    driver: ArtworkDriver,
    effect: SongChangeEffect,
    fromProgress: Float = 0f,
    waitForArt: Boolean = true,
): List<DriverStep> {
    if (driver == ArtworkDriver.MIX || driver == ArtworkDriver.NONE) return emptyList()
    val start = fromProgress.coerceIn(0f, 1f)
    val steps = mutableListOf<DriverStep>()
    if (start == 0f && waitForArt) steps += DriverStep.WaitForArt(SONG_CHANGE_ART_WAIT_MAX_MS)
    val remaining = 1f - start
    if (remaining > 0f) {
        steps += DriverStep.Tween(1f, (effect.durationMs * remaining).roundToInt().coerceAtLeast(1))
    }
    return steps
}

/**
 * Wall progress for the next mix sample. The crossfade engine's progress only grows; a drop by more than
 * [MIX_RESTART_DROP] is a new mix and starts over.
 */
internal fun nextMixProgress(
    previousProgress: Float,
    previousMixProgress: Float,
    mixProgress: Float,
): Float {
    if (mixProgress.isNaN()) return previousProgress.coerceIn(0f, 1f)
    val clamped = mixProgress.coerceIn(0f, 1f)
    return if (clamped < previousMixProgress - MIX_RESTART_DROP) clamped else maxOf(previousProgress, clamped).coerceIn(0f, 1f)
}

internal const val MIX_RESTART_DROP = 0.25f
internal const val MIX_COMPLETED_PROGRESS = 0.5f

/** Which layer is on top: the old cover below, the new cover above, in both shader and crossfade runs. */
internal const val SONG_CHANGE_OLD_ROLE = 0
internal const val SONG_CHANGE_NEW_ROLE = 1

/**
 * Compose-layer alpha of one pane. The shader run draws both panes opaque and lets the shader output its own
 * transparency; the crossfade fades the new pane over the whole old one.
 */
internal fun songChangeLayerAlpha(
    renderer: SongChangeRenderer,
    role: Int,
    progress: Float,
): Float {
    val p = progress.coerceIn(0f, 1f)
    return when (renderer) {
        SongChangeRenderer.CROSSFADE -> if (role == SONG_CHANGE_NEW_ROLE) p else 1f
        SongChangeRenderer.SHADER -> 1f
        SongChangeRenderer.NONE -> if (role == SONG_CHANGE_NEW_ROLE) 0f else 1f
    }
}

/** Fraction of the new cover the timeline has revealed; at 0 only the old cover shows, at 1 only the new one. */
internal fun songChangeReveal(
    renderer: SongChangeRenderer,
    progress: Float,
): Float =
    when (renderer) {
        SongChangeRenderer.NONE -> 0f
        SongChangeRenderer.CROSSFADE, SongChangeRenderer.SHADER -> progress.coerceIn(0f, 1f)
    }

/** Uniform direction passed to the shader: +1 Next, -1 Previous. */
internal fun songChangeDirectionUniform(direction: Int): Int = if (direction < 0) -1 else 1

/** What a skip landing on a running session does. */
internal enum class SkipRestart {
    /** Still waiting for the previous incoming art (progress 0): retarget the wait to the newest song, old cover stays. */
    RETARGET_WAITING,

    /** The incoming pane was already showing/ready: restart cleanly from that pane as the new outgoing cover. */
    RESTART_FROM_INCOMING,
}

internal fun skipRestartMode(
    progress: Float,
    incomingReady: Boolean,
): SkipRestart = if (progress <= 0f || !incomingReady) SkipRestart.RETARGET_WAITING else SkipRestart.RESTART_FROM_INCOMING

/**
 * The outgoing pane of a fresh session after a skip. Normally the incoming pane of the session that was running, since
 * that is what is on screen; until that pane was actually shown ([incomingShown] false) the pane that was really on
 * screen stays the outgoing one, so the effect is not played over a blank or never-seen cover.
 */
internal fun restartOutgoingSlot(
    runningIncoming: Int?,
    runningOutgoing: Int?,
    shown: Int,
    incomingShown: Boolean,
): Int =
    when {
        runningIncoming == null || runningOutgoing == null -> shown
        incomingShown -> runningIncoming
        else -> runningOutgoing
    }

/**
 * The incoming pane is on screen from the reveal midpoint on and only if its art has arrived. The timeline decides,
 * not the artwork alone.
 */
internal fun incomingPaneWasShown(
    progress: Float,
    incomingReady: Boolean,
): Boolean = progress >= SONG_CHANGE_VISIBLE_PROGRESS && incomingReady
