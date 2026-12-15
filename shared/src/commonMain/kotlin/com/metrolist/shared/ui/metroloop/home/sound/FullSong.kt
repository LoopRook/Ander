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
    ) : FullSongEffect

    /** Forget the kept queue, in memory and in storage. */
    data object DropKept : FullSongEffect
}

data class FullSongStep(
    val model: FullSongModel,
    val effects: List<FullSongEffect> = emptyList(),
)

/** True when the queue the owner now has is not the one-song queue the Full song made (compared by entry keys). */
fun fullSongQueueChanged(
    expectedKeys: List<Long>,
    keysNow: List<Long>,
): Boolean = expectedKeys != keysNow

private fun FullSongModel.ends(play: Boolean): FullSongStep =
    FullSongStep(FullSongModel(), if (kept) listOf(FullSongEffect.ReturnKept(play)) else emptyList())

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
            if (model.active) model.dropped() else FullSongStep(model)
        }

        is FullSongEvent.ClipsAllowed -> {
            // Casting or Listen Together began: the song carries on as the owner's own music and nothing returns later.
            if (!event.allowed && model.active) model.dropped() else FullSongStep(model)
        }
    }

private fun start(
    model: FullSongModel,
    event: FullSongEvent.Start,
): FullSongStep {
    if (!event.allowed) {
        return FullSongStep(FullSongModel(), buildList {
            if (model.kept) add(FullSongEffect.DropKept)
            add(FullSongEffect.PlayNormally(event.song))
        })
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
