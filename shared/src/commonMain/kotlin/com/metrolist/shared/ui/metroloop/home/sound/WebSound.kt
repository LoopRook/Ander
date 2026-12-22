/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the clip state machine for "Go somewhere new". Pure: no player, no clock, no Android.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import kotlinx.coroutines.flow.StateFlow

enum class ClipPhase { IDLE, LOADING, PLAYING, FULL_SONG }

// T87: the clip reducer only ever holds IDLE, LOADING and PLAYING. FULL_SONG is added by the controller (see FullSong.kt),
// so a clip can play over a Full song and the state is FULL_SONG again when it ends.

data class WebSoundState(
    val phase: ClipPhase = ClipPhase.IDLE,
    val artistId: String? = null,
    val song: SongItem? = null,
    val startMs: Long = 0,
    val lengthMs: Long = 0,
    val clipsAllowed: Boolean = true,
)

/** What the web's two home styles see of the clip player. They draw [state] and send taps; nothing else. */
interface WebSound {
    val state: StateFlow<WebSoundState>

    /** 0..1 of the clip played, read while drawing. */
    fun progress(): Float

    fun play(
        artistId: String,
        sample: Sample,
    )

    /** Ends the clip and gives the music back. */
    fun stop()

    /** The listener paused the clip: it ends and nothing else starts. The music it held stays paused where it was. */
    fun pause()

    /**
     * T87. Ends the clip, keeps the owner's queue, and plays this one song from the start as a normal play. When it ends,
     * or the owner presses next, the kept queue returns. `state.phase` is FULL_SONG until then.
     */
    fun fullSong(
        artistId: String,
        song: SongItem,
    )

    /**
     * T87. Gets the first clip ready ahead of time: makes the clip player and warms the stream lookup once per app start,
     * with no sound, and not on metered data with Data Saver on. [song] is any song the lookup can be done for.
     */
    fun warmUp(song: SongItem)
}

/** A clip that has not started making sound after this long ends quietly and the music comes back. */
const val CLIP_LOAD_TIMEOUT_MS = 8_000L

/**
 * T103. The longest a tap waits for the player service, and the longest the stream lookup may take after that. The music is
 * paused meanwhile, and a sample that starts later than this is no longer what the owner expects.
 */
const val CLIP_WAIT_MAX_MS = 20_000L

const val CLIP_SECONDS_DEFAULT = 15

/** The values of the Clip length setting. They are stored as seconds, so they are never renumbered. */
val CLIP_SECONDS_CHOICES: List<Int> = listOf(10, 15, 20, 30)

/** The stored clip length, or the default when it is not one of the choices. */
fun clipSecondsOf(stored: Int): Int = if (stored in CLIP_SECONDS_CHOICES) stored else CLIP_SECONDS_DEFAULT

const val CLIP_FADE_IN_MS = 150L
const val CLIP_FADE_OUT_MS = 300L

/** The clip player is released after this long without a clip. */
const val CLIP_IDLE_RELEASE_MS = 60_000L

/** The longest a give-back may last without the music playing, failing or being stopped: then it is treated as over. */
const val GIVE_BACK_TIMEOUT_MS = 20_000L

/** The clip's volume share at [playedMs] of [lengthMs]: 150 ms in, 300 ms out, 1 between. */
fun clipFade(
    playedMs: Long,
    lengthMs: Long,
): Float {
    val fadeIn = (playedMs.toFloat() / CLIP_FADE_IN_MS).coerceIn(0f, 1f)
    val fadeOut = ((lengthMs - playedMs).toFloat() / CLIP_FADE_OUT_MS).coerceIn(0f, 1f)
    return minOf(fadeIn, fadeOut)
}

/**
 * Seek sources that are the owner's own: the app's seek bar and skip buttons (also a skip press that seeks in a podcast),
 * lyrics taps, the notification / headset / car / TV, and a connected device. A name that is in neither this set nor
 * [APP_SEEK_SOURCES] fails the source scan in `SeekSourceNamesTest`, so a new one cannot slip in unclassified.
 */
val OWNER_SEEK_SOURCES: Set<String> =
    setOf("other", "seek_bar", "player_skip", "podcast_seek", "lyrics_tap", "media_session", "device_connect")

/**
 * Seek sources where the app moves on its own: queue restore, error recovery, SponsorBlock, video mode and crossfade
 * replacement, silence skipping, and a Listen Together room. They never end a clip.
 */
val APP_SEEK_SOURCES: Set<String> =
    setOf("queue_restore", "recovery", "sponsorblock", "replacement", "silence_skip", "listen_together")

fun isOwnerSeekSource(name: String): Boolean = name in OWNER_SEEK_SOURCES

/** How much of the clip has played, 0..1. A clip with no length reads 0. */
fun clipProgress(
    positionMs: Long,
    startMs: Long,
    lengthMs: Long,
): Float = if (lengthMs <= 0) 0f else ((positionMs - startMs).toFloat() / lengthMs).coerceIn(0f, 1f)

/**
 * The machine's whole memory. [token] names the clip that is current: every start and every end moves it on, and every
 * event from the player carries the token it was started with, so an answer for an older clip changes nothing.
 * [pausedByUs] is true only while the owner's music was playing when the first clip began and nobody has touched it since.
 */
data class ClipModel(
    val state: WebSoundState = WebSoundState(),
    val token: Long = 0,
    val pausedByUs: Boolean = false,
)

sealed interface ClipEvent {
    /** A tap. [musicPlaying] is whether the owner's music wants to play right now. */
    data class Play(
        val artistId: String,
        val sample: Sample,
        val musicPlaying: Boolean,
    ) : ClipEvent

    /** Leaving Home, locking the screen, a quarter of the web out of view: end the clip, give the music back. */
    data object Stop : ClipEvent

    /** False while casting or in Listen Together. */
    data class ClipsAllowed(
        val allowed: Boolean,
    ) : ClipEvent

    /** The owner's music started playing while a clip was on (headset, notification, mini player, another song picked). */
    data object MusicStarted : ClipEvent

    /**
     * The owner paused or stopped the music while a clip was on: the middle tapped, a headset pause key, the sleep timer,
     * pause on mute, the car, the TV leaving the app. The music was already paused by the clip, so only the command itself tells.
     */
    data object OwnerPaused : ClipEvent

    /** The owner moved the music while a clip was on: next, previous, seek, or another queue. */
    data object OwnerMoved : ClipEvent

    /** The service is going away: the clip ends and the music is not touched. */
    data object Shutdown : ClipEvent

    /** T87. A Full song starts or returns the kept queue: the clip ends and the music is not touched (it is being replaced). */
    data object MusicReplaced : ClipEvent

    data class Ready(
        val token: Long,
    ) : ClipEvent

    data class Ended(
        val token: Long,
    ) : ClipEvent

    data class Failed(
        val token: Long,
        val errorType: String? = null,
    ) : ClipEvent

    data class LoadTimedOut(
        val token: Long,
    ) : ClipEvent

    /** A call, another app, or unplugged headphones took the sound. */
    data class FocusLost(
        val token: Long,
    ) : ClipEvent
}

sealed interface ClipEffect {
    data object PauseMusic : ClipEffect

    data object ResumeMusic : ClipEffect

    /** Carry on playing after the owner's own next, previous or seek has taken effect (the player does this after it). */
    data object ResumeAfterMove : ClipEffect

    data class StartClip(
        val token: Long,
        val song: SongItem,
        val startMs: Long,
        val lengthMs: Long,
    ) : ClipEffect

    data object StopClip : ClipEffect
}

/** True while a clip has paused music that was playing: everything that records "was it playing" must say yes. */
val ClipModel.holdingMusic: Boolean get() = pausedByUs && active()

data class ClipStep(
    val model: ClipModel,
    val effects: List<ClipEffect> = emptyList(),
)

internal fun ClipModel.active() = state.phase == ClipPhase.LOADING || state.phase == ClipPhase.PLAYING

private fun ClipModel.idle(
    resume: Boolean,
    afterMove: Boolean = false,
): ClipStep =
    ClipStep(
        copy(
            state = WebSoundState(clipsAllowed = state.clipsAllowed),
            token = token + 1,
            pausedByUs = false,
        ),
        buildList {
            add(ClipEffect.StopClip)
            if (resume && pausedByUs) add(if (afterMove) ClipEffect.ResumeAfterMove else ClipEffect.ResumeMusic)
        },
    )

/** `(model, event) -> model + effects`. Effects run in order: the music is paused before the clip starts. */
fun reduceClip(
    model: ClipModel,
    event: ClipEvent,
): ClipStep =
    when (event) {
        is ClipEvent.Play -> {
            play(model, event)
        }

        ClipEvent.Stop -> {
            if (model.active()) model.idle(resume = true) else ClipStep(model)
        }

        is ClipEvent.ClipsAllowed -> {
            val allowed = model.copy(state = model.state.copy(clipsAllowed = event.allowed))
            // Casting or Listen Together began: the clip ends and the music is given back as it was before the clip, so the
            // handover sees it playing.
            if (!event.allowed && model.active()) allowed.idle(resume = true) else ClipStep(allowed)
        }

        ClipEvent.MusicStarted, ClipEvent.OwnerPaused, ClipEvent.Shutdown, ClipEvent.MusicReplaced -> {
            if (model.active()) model.idle(resume = false) else ClipStep(model)
        }

        ClipEvent.OwnerMoved -> {
            if (model.active()) model.idle(resume = true, afterMove = true) else ClipStep(model)
        }

        is ClipEvent.Ready -> {
            if (model.state.phase == ClipPhase.LOADING && event.token == model.token) {
                ClipStep(model.copy(state = model.state.copy(phase = ClipPhase.PLAYING)))
            } else {
                ClipStep(model)
            }
        }

        is ClipEvent.Ended -> {
            ifCurrent(model, event.token) { it.idle(resume = true) }
        }

        is ClipEvent.Failed -> {
            ifCurrent(model, event.token) { it.idle(resume = true) }
        }

        is ClipEvent.LoadTimedOut -> {
            if (model.state.phase == ClipPhase.LOADING) ifCurrent(model, event.token) { it.idle(resume = true) } else ClipStep(model)
        }

        is ClipEvent.FocusLost -> {
            ifCurrent(model, event.token) { it.idle(resume = false) }
        }
    }

private inline fun ifCurrent(
    model: ClipModel,
    token: Long,
    end: (ClipModel) -> ClipStep,
): ClipStep = if (model.active() && token == model.token) end(model) else ClipStep(model)

private fun play(
    model: ClipModel,
    event: ClipEvent.Play,
): ClipStep {
    val state = model.state
    if (!state.clipsAllowed || event.sample.lengthMs <= 0) return ClipStep(model)
    val firstClip = !model.active()
    val token = model.token + 1
    val pausing = firstClip && event.musicPlaying
    val sample = event.sample
    return ClipStep(
        ClipModel(
            state =
                state.copy(
                    phase = ClipPhase.LOADING,
                    artistId = event.artistId,
                    song = sample.song,
                    startMs = sample.startMs,
                    lengthMs = sample.lengthMs,
                ),
            token = token,
            // A second tap mid-clip keeps what the first one decided: the music stays paused and is given back once.
            pausedByUs = if (firstClip) pausing else model.pausedByUs,
        ),
        buildList {
            if (pausing) add(ClipEffect.PauseMusic)
            add(ClipEffect.StartClip(token, sample.song, sample.startMs, sample.lengthMs))
        },
    )
}
