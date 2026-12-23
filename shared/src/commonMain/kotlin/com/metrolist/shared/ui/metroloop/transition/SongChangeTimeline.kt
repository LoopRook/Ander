// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect

/** How long a skip waits for the incoming picture before revealing it; the old cover stays whole meanwhile. */
internal const val SONG_CHANGE_ART_WAIT_MAX_MS = 800

/** Frames drawn at progress 0 after the picture is ready, warming the compiled shader and cover textures before motion. */
internal const val SONG_CHANGE_WARM_FRAMES = 2

/** Progress at which the title contrast follows the incoming cover and a skip restarts from it. */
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
 * Steps that take a shader session to the end: wait for the new picture, then run the effect's own duration. Both
 * manual and automatic changes use this; crossfade/Automix follows the mix instead.
 */
internal fun planDriverSteps(
    driver: ArtworkDriver,
    effect: SongChangeEffect,
): List<DriverStep> =
    when (driver) {
        ArtworkDriver.MIX, ArtworkDriver.NONE -> {
            emptyList()
        }

        ArtworkDriver.MANUAL_SKIP, ArtworkDriver.NATURAL -> {
            listOf(
                DriverStep.WaitForArt(SONG_CHANGE_ART_WAIT_MAX_MS),
                DriverStep.Tween(1f, effect.durationMs),
            )
        }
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
 * Compose-layer weight of one pane in the plain crossfade fallback. By default the two panes are summed in an
 * offscreen layer, which blends their premultiplied colours and alpha exactly even where a cover is transparent.
 * Stacked panes (the full-bleed host with its own opaque background) fade the new pane in over the whole old one.
 */
internal fun songChangeLayerAlpha(
    renderer: SongChangeRenderer,
    role: Int,
    progress: Float,
    summed: Boolean = true,
): Float {
    if (renderer == SongChangeRenderer.SHADER) return 1f
    val p = progress.coerceIn(0f, 1f)
    if (!summed) return if (role == SONG_CHANGE_NEW_ROLE) p else 1f
    return if (role == SONG_CHANGE_NEW_ROLE) p else 1f - p
}

/** Whether the incoming pane is treated as on screen: from halfway and only when its art has arrived. */
internal fun incomingPaneWasShown(
    progress: Float,
    incomingReady: Boolean,
): Boolean = progress >= SONG_CHANGE_VISIBLE_PROGRESS && incomingReady

/**
 * The outgoing slot a skip landing on a running session restarts from. Before halfway, or until the incoming art is
 * ready, the old outgoing pane stays the outgoing one so a second skip never jumps to the full new cover; once the
 * incoming pane has been shown past halfway it becomes the new outgoing cover.
 */
internal fun skipOutgoingSlot(
    runningIncoming: Int?,
    runningOutgoing: Int?,
    shown: Int,
    progress: Float,
    incomingReady: Boolean,
): Int =
    when {
        runningIncoming == null || runningOutgoing == null -> shown
        incomingPaneWasShown(progress, incomingReady) -> runningIncoming
        else -> runningOutgoing
    }

/** What stays on screen when a song change ends. */
internal data class SongChangeEnd(
    val coverKeepsIncoming: Boolean,
    val backgroundKeepsIncoming: Boolean,
)

/**
 * MetroLoop: T129. A crossfade can end on either song, and the engine's last sample says which: the new song is current, or
 * the mix was past halfway. Cover and background then stay on that same song. A skip always ends on the new song; when it is
 * cut short before halfway, the background keeps its old pane only to fade it to the new song's colours.
 */
internal fun songChangeEnd(
    mixed: Boolean,
    progress: Float,
    mixCurrentIsIncoming: Boolean,
    mixProgress: Float,
): SongChangeEnd {
    if (!mixed) return SongChangeEnd(true, progress >= SONG_CHANGE_VISIBLE_PROGRESS)
    val keepIncoming = mixCurrentIsIncoming || mixProgress > MIX_COMPLETED_PROGRESS
    return SongChangeEnd(keepIncoming, keepIncoming)
}
