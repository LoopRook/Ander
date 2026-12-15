/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: Full song and return. Pure: the decisions only; the service keeps and restores the real queue.
 *
 * A Full song plays one song through the normal player while the owner's queue is kept aside. When the song ends, or the
 * owner presses next, the kept queue comes back where it was, playing only if it was playing. If the owner plays anything
 * else or edits the queue, the kept queue is dropped for good and their choice wins.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.SongItem

/**
 * [active] while a Full song is the owner's music. [kept] while a queue is kept aside to return to (not when the owner had
 * no queue). [keptWasPlaying] is whether that music was playing, counting music a clip was holding paused.
 */
data class FullSongModel(
    val active: Boolean = false,
    val artistId: String? = null,
    val song: SongItem? = null,
    val kept: Boolean = false,
    val keptWasPlaying: Boolean = false,
    /**
     * The one-song queue of a Full song that had no queue before it is still the live queue after the song ended. It is not the
     * owner's queue: it is never saved as theirs, until they change the queue.
     */
    val leftover: Boolean = false,
)

sealed interface FullSongEvent {
    /**
     * The Full song button. [allowed] is false while casting or in Listen Together. [playing] is whether the owner's music
     * was playing before any clip. [hasQueue] is whether the owner has a queue to keep.
     */
    data class Start(
        val artistId: String,
        val song: SongItem,
        val allowed: Boolean,
        val playing: Boolean,
        val hasQueue: Boolean,
    ) : FullSongEvent

    /** The song reached its end. [stopAfterSong] is the sleep timer's "end of song". */
    data class SongEnded(
        val stopAfterSong: Boolean,
    ) : FullSongEvent

    /** The owner pressed next (app, notification, headset, car). */
    data object OwnerNext : FullSongEvent

    /** The one-song queue was replaced or edited: another play, add, play next, remove, reorder. */
    data object QueueChanged : FullSongEvent

    /** False while casting or in Listen Together. */
    data class ClipsAllowed(
        val allowed: Boolean,
    ) : FullSongEvent

    /** The song cannot play: offline and not saved, deleted or blocked, or a terminal playback error. */
    data object Failed : FullSongEvent
}

sealed interface FullSongEffect {
    /** Save the owner's queue, index, position, modes and title in memory and in storage. */
    data class KeepQueue(
        val wasPlaying: Boolean,
    ) : FullSongEffect

    /** Play this one song from the start through the normal player, with no radio or autoplay after it. */
    data class PlayFull(
        val song: SongItem,
    ) : FullSongEffect

    /** Casting or Listen Together: play the song the normal way, keeping nothing. */
    data class PlayNormally(
        val song: SongItem,
    ) : FullSongEffect

    /** Put the kept queue back where it was; clear it from storage. [play] only if it was playing. */
    data class ReturnKept(
        val play: Boolean,
        /** The Full song could not play: the app's own error message is still shown, so the return must not clear it. */
        val afterFailure: Boolean = false,
    ) : FullSongEffect

    /** Forget the kept queue, in memory and in storage. Only for the owner's own choice (another play or an edit). */
    data object DropKept : FullSongEffect

    /**
     * Casting or Listen Together is starting: the live queue becomes the Full song followed by the kept queue from its current
     * song onward, in the owner's order, and the kept copy is cleared. Nothing of the owner's queue is lost.
     */
    data object MergeKept : FullSongEffect
}

data class FullSongStep(
    val model: FullSongModel,
    val effects: List<FullSongEffect> = emptyList(),
)

/**
 * A kept queue is used at the next start only if it is newer than the normal saved queue (a tie goes to the normal one): a
 * newer normal save means the
 * owner changed the queue after the Full song began, and their choice wins. Both are the times (ms) the states were written;
 * 0 means unknown (an older save).
 */
fun keptQueueIsFresh(
    keptSavedAtMs: Long,
    normalSavedAtMs: Long,
): Boolean = keptSavedAtMs > normalSavedAtMs

/** True when the queue the owner now has is not the one-song queue the Full song made (compared by entry keys). */
fun fullSongQueueChanged(
    expectedKeys: List<Long>,
    keysNow: List<Long>,
): Boolean = expectedKeys != keysNow

private fun FullSongModel.ends(
    play: Boolean,
    afterFailure: Boolean = false,
): FullSongStep =
    if (kept) {
        FullSongStep(FullSongModel(), listOf(FullSongEffect.ReturnKept(play, afterFailure)))
    } else {
        // No queue before it: nothing returns, and the one-song queue that is left is never saved as the owner's.
        FullSongStep(FullSongModel(leftover = true))
    }

private fun FullSongModel.dropped(): FullSongStep =
    FullSongStep(FullSongModel(), if (kept) listOf(FullSongEffect.DropKept) else emptyList())

fun reduceFullSong(
    model: FullSongModel,
    event: FullSongEvent,
): FullSongStep =
    when (event) {
        is FullSongEvent.Start -> {
            start(model, event)
        }

        is FullSongEvent.SongEnded -> {
            if (model.active) model.ends(play = model.keptWasPlaying && !event.stopAfterSong) else FullSongStep(model)
        }

        FullSongEvent.OwnerNext -> {
            if (model.active) model.ends(play = model.keptWasPlaying) else FullSongStep(model)
        }

        FullSongEvent.QueueChanged -> {
            if (model.active) model.dropped() else FullSongStep(FullSongModel())
        }

        is FullSongEvent.ClipsAllowed -> {
            // Casting or Listen Together began: the kept queue is merged in behind the song, so nothing is lost, and the song
            // carries on as the owner's own music.
            when {
                event.allowed || !(model.active || model.leftover) -> FullSongStep(model)
                model.kept -> FullSongStep(FullSongModel(), listOf(FullSongEffect.MergeKept))
                else -> FullSongStep(FullSongModel())
            }
        }

        FullSongEvent.Failed -> {
            if (model.active) model.ends(play = false, afterFailure = true) else FullSongStep(model)
        }
    }

private fun start(
    model: FullSongModel,
    event: FullSongEvent.Start,
): FullSongStep {
    if (!event.allowed) {
        // An ordinary play replaces the queue, as any play does; a queue still kept comes back first so it is not lost.
        return FullSongStep(
            FullSongModel(),
            buildList {
                if (model.kept) add(FullSongEffect.ReturnKept(play = false))
                add(FullSongEffect.PlayNormally(event.song))
            },
        )
    }
    if (model.active) {
        // A second Full song replaces the song; the queue kept first is still the one that returns.
        return FullSongStep(
            model.copy(artistId = event.artistId, song = event.song),
            listOf(FullSongEffect.PlayFull(event.song)),
        )
    }
    return FullSongStep(
        FullSongModel(
            active = true,
            artistId = event.artistId,
            song = event.song,
            kept = event.hasQueue,
            keptWasPlaying = event.hasQueue && event.playing,
        ),
        buildList {
            if (event.hasQueue) add(FullSongEffect.KeepQueue(event.playing))
            add(FullSongEffect.PlayFull(event.song))
        },
    )
}
