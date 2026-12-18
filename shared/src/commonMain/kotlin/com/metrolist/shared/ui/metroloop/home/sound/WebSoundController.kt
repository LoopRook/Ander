/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: runs the clip state machine against a real player. Platform free: the Android service gives it the owner's music
 * and a clip engine. Everything here runs on one thread (the service's main thread).
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.Sample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The owner's own music, as far as a clip needs it. */
interface ClipMusic {
    /** True while the music wants to play (playing or about to). */
    val wantsToPlay: Boolean

    fun pause()

    fun resume()

    /**
     * The owner's next, previous, seek or queue pick has just been issued, and the music was playing before the clip: make
     * it play from the new place. The player applies such a command after this call returns, so an implementation must act
     * after it (post to the main thread), then check whether the music already plays.
     */
    fun resumeAfterOwnerMove()
}

/** What the owner did to the music. The player reports each command before it acts on it. */
enum class ClipOwnerCommand {
    /** Play, resume, or start a song. */
    PLAY,

    /** Pause or stop: a headset key, the sleep timer, pause on mute, the car, a stop. */
    PAUSE,

    /** Next, previous, seek, or another queue. */
    MOVE,
}

/** What the clip engine tells the controller. Every call carries the token the clip was started with. */
interface ClipEngineEvents {
    fun onReady(token: Long)

    fun onEnded(token: Long)

    fun onFailed(token: Long)

    fun onFailed(
        token: Long,
        errorType: String,
    ) = onFailed(token)

    fun onFocusLost(token: Long)

    /** T103. The engine began its stream lookup: it gets [CLIP_WAIT_MAX_MS] instead of the load timeout. */
    fun onLookupStarted(token: Long) = Unit

    /** T103. The stream lookup finished and the clip player is being opened: its own load timeout starts now. */
    fun onLookupFinished(token: Long) = Unit
}

/** The second, quiet player. [start] replaces any clip already on. */
interface ClipEngine {
    var events: ClipEngineEvents?

    fun start(
        token: Long,
        song: SongItem,
        startMs: Long,
        lengthMs: Long,
    )

    fun stop()

    /** Where the clip is in its song, in milliseconds. */
    fun positionMs(): Long

    /** T87. Gets the clip player and the stream lookup ready, once per app start, with no sound. */
    fun warmUp(song: SongItem) = Unit
}

/**
 * T87. The owner's queue, as far as a Full song needs it. Every call happens on the service's main thread. The host also
 * watches the queue it made for the Full song and calls [WebSoundController.onQueueChanged] when the owner changes it.
 */
interface FullSongHost {
    /** Does the owner have a queue to keep? */
    val hasQueue: Boolean

    /** Saves the queue, its index, position, modes and title in memory and in storage. [wasPlaying] is stored with it. */
    fun keepQueue(wasPlaying: Boolean)

    /**
     * Plays this one song from the start through the normal player; no radio or autoplay extends it. False when the player
     * did not take the queue (for example another device is in control): the controller then undoes what it started.
     */
    fun playFullSong(song: SongItem): Boolean

    /** Plays the song the normal way (casting or Listen Together). Keeps nothing. */
    fun playNormally(song: SongItem)

    /**
     * Puts the kept queue back at its index and position, playing only if [play]; clears it from storage. [afterFailure]: the
     * Full song could not play and the app's error message is still shown, so the player's error state must be left alone.
     */
    fun returnKept(
        play: Boolean,
        afterFailure: Boolean = false,
    )

    /** Forgets the kept queue, in memory and in storage. */
    fun dropKept()

    /**
     * Makes the live queue the Full song followed by the kept queue from its current song onward, in the owner's order, and
     * clears the kept copy. Called before a cast hand-off or a Listen Together room reads the queue.
     */
    fun mergeKept()

    /** True when the queue is not the one-song queue the host made (an edit or another play the host has not been told of yet). */
    fun queueChangedSinceMade(): Boolean

    /** The service is going away. The kept queue stays in storage: it comes back at the next start. */
    fun shutdown() = Unit
}

class WebSoundController(
    private val scope: CoroutineScope,
    private val music: ClipMusic,
    private val engine: ClipEngine,
    private val loadTimeoutMs: Long = CLIP_LOAD_TIMEOUT_MS,
    /**
     * Called once each time a clip stops holding the music, whatever the reason, after the music has been put in its final
     * state (given back, or left paused). The service saves the playback state again here, so the file never keeps "playing"
     * for music the owner paused, and never gets "paused" for music that was given back.
     */
    private val onHoldEnded: () -> Unit = {},
    /** T87. Null with Home style Metrolist: a Full song then does nothing. */
    private val full: FullSongHost? = null,
    /** T103. Debug-build clip steps; the default sink is silent. */
    private val trace: ClipTrace = ClipTrace(),
) : WebSound,
    ClipEngineEvents {
    private var model = ClipModel()
    private var timeout: Job? = null
    private var ownDepth = 0
    private var fullModel = FullSongModel()
    private var giveBackTimer: Job? = null
    private var giveBack = false
    private val _state = MutableStateFlow(model.state)
    override val state: StateFlow<WebSoundState> = _state.asStateFlow()
    private val _fullSongActive = MutableStateFlow(false)
    val fullSongActiveFlow: StateFlow<Boolean> = _fullSongActive.asStateFlow()

    /** T87. True while a Full song is the owner's music: the one-song queue must not be extended. */
    val fullSongActive: Boolean get() = fullModel.active

    /**
     * T87. The live queue is a Full song's one-song queue that is not the owner's (also after it ended, until the owner
     * changes the queue).
     */
    val keepsOneSongQueue: Boolean get() = fullModel.active || fullModel.leftover

    /** T87. Counts the times a Full song has handed the owner's queue back. A late "resume after a move" checks it. */
    var returnCount: Long = 0
        private set

    init {
        engine.events = this
    }

    /** True while a clip holds music it paused: whatever records "was it playing" must say yes. */
    val holdingMusic: Boolean get() = model.holdingMusic

    /**
     * True from the moment held music is given back (the resume, or the resume after a move) until it really plays. While the
     * song loads the player's own "is playing" is still false, so whatever records or hands over the playing state must also
     * say yes here. It clears when the music plays ([onMusicPlaying]), gives up ([onMusicIdle]), the owner pauses or stops
     * it, a new clip takes the hold, the service shuts down, or [GIVE_BACK_TIMEOUT_MS] passes: it cannot stick on.
     */
    val givingBack: Boolean get() = giveBack

    /** What the saved state and a cast hand-off must treat as "playing": held by a clip, or being given back. */
    val keepsMusicOn: Boolean get() = model.holdingMusic || giveBack

    /** The owner's music is really playing now (the player's own "is playing" turned true). */
    fun onMusicPlaying() = endGiveBack(save = false)

    /**
     * The owner's music no longer wants to play (it failed for good, was offline, or focus was refused). Ignored while it still
     * wants to play, so a late report cannot cut a give-back that is working.
     */
    fun onMusicIdle() {
        if (!music.wantsToPlay) endGiveBack(save = true)
    }

    private fun startGiveBack() {
        giveBack = true
        giveBackTimer?.cancel()
        giveBackTimer =
            scope.launch {
                delay(GIVE_BACK_TIMEOUT_MS)
                giveBackTimer = null
                endGiveBack(save = true)
            }
    }

    private fun endGiveBack(save: Boolean) {
        giveBackTimer?.cancel()
        giveBackTimer = null
        if (!giveBack) return
        giveBack = false
        // The saved state was written as "playing" for a give-back that did not end in playing: write the truth.
        if (save) onHoldEnded()
    }

    override fun progress(): Float {
        val current = model.state
        if (current.phase != ClipPhase.PLAYING) return 0f
        return clipProgress(engine.positionMs(), current.startMs, current.lengthMs)
    }

    override fun play(
        artistId: String,
        sample: Sample,
    ) = dispatch(ClipEvent.Play(artistId, sample, music.wantsToPlay))

    override fun stop() = dispatch(ClipEvent.Stop)

    // Only a clip that is on: music already being given back must not be recorded as paused.
    override fun pause() {
        if (model.active()) dispatch(ClipEvent.OwnerPaused)
    }

    /**
     * T99. Play arrived from outside the app (headphones, the notification, the car). True when a clip was on: the press only
     * stopped the clip and the music stays paused, as with a tap on the middle.
     */
    fun onOutsidePlay(): Boolean {
        if (!model.active()) return false
        dispatch(ClipEvent.OwnerPaused)
        return true
    }

    override fun fullSong(
        artistId: String,
        song: SongItem,
    ) {
        val host = full ?: return
        // A clip holding the music still counts as playing: "playing" means as it was before the clip.
        val playing = music.wantsToPlay || model.holdingMusic
        runFull(FullSongEvent.Start(artistId, song, model.state.clipsAllowed, playing, host.hasQueue && !fullModel.leftover))
    }

    override fun warmUp(song: SongItem) = engine.warmUp(song)

    /** T87. The song reached its end. True when the kept queue came back: the normal end-of-song handling must stop there. */
    fun onSongEnded(stopAfterSong: Boolean): Boolean = runFull(FullSongEvent.SongEnded(stopAfterSong))

    /** T87. The owner pressed next. True when the kept queue came back: the next is done and must not also skip. */
    fun onOwnerNext(): Boolean = runFull(FullSongEvent.OwnerNext)

    /** T87. The one-song queue was replaced or edited: the kept queue is dropped and the owner's choice wins. */
    fun onQueueChanged() {
        runFull(FullSongEvent.QueueChanged)
    }

    /** T87. The song cannot play (offline, deleted, blocked, a terminal error). True when the kept queue came back, paused. */
    fun onFullSongFailed(): Boolean = runFull(FullSongEvent.Failed)

    /** T87. Casting or a Listen Together room is about to read the queue: merge the kept queue in behind the song first. */
    fun beforeHandover() {
        runFull(FullSongEvent.ClipsAllowed(false))
    }

    private fun runFull(event: FullSongEvent): Boolean {
        val host = full ?: return false
        if ((event is FullSongEvent.SongEnded || event === FullSongEvent.OwnerNext || event === FullSongEvent.Failed) &&
            (fullModel.active || fullModel.leftover) && host.queueChangedSinceMade()
        ) {
            // The owner changed the queue a moment ago and the watcher has not told us yet: their choice wins, no return.
            runFull(FullSongEvent.QueueChanged)
            return false
        }
        val before = fullModel
        val step = reduceFullSong(fullModel, event)
        fullModel = step.model
        if (before.active && !step.model.active) trace.fullSong("ended", before.artistId.orEmpty())
        var returned = false
        for (effect in step.effects) {
            when (effect) {
                is FullSongEffect.KeepQueue -> {
                    host.keepQueue(effect.wasPlaying)
                }

                is FullSongEffect.PlayFull -> {
                    // The clip ends without giving the old music back: it is being replaced.
                    dispatch(ClipEvent.MusicReplaced)
                    publish()
                    if (!host.playFullSong(effect.song)) {
                        // The player did not take it. A first Full song is undone; a second one leaves the first as it was.
                        if (before.active) {
                            fullModel = before
                        } else {
                            val wasKept = fullModel.kept
                            fullModel = FullSongModel()
                            if (wasKept) host.dropKept()
                        }
                    } else {
                        trace.fullSong("started", step.model.artistId.orEmpty())
                    }
                }

                is FullSongEffect.PlayNormally -> {
                    host.playNormally(effect.song)
                }

                is FullSongEffect.ReturnKept -> {
                    trace.fullSong(if (effect.play) "returned" else "returned paused", before.artistId.orEmpty())
                    dispatch(ClipEvent.MusicReplaced)
                    returnCount++
                    host.returnKept(effect.play, effect.afterFailure)
                    // A queue returned to playing is a give-back: until it really plays, the saved state and a cast hand-off
                    // must read it as playing, as for a clip's give-back.
                    if (effect.play) startGiveBack()
                    returned = true
                }

                FullSongEffect.DropKept -> {
                    host.dropKept()
                }

                FullSongEffect.MergeKept -> {
                    host.mergeKept()
                }
            }
        }
        publish()
        return returned
    }

    /** The clip's own state while a clip is on; otherwise FULL_SONG while a Full song is the owner's music. */
    private fun publish() {
        _fullSongActive.value = fullModel.active
        val clip = model.state
        ClipMiddle.clipArtistId =
            when {
                clip.phase == ClipPhase.LOADING || clip.phase == ClipPhase.PLAYING -> clip.artistId
                fullModel.active -> fullModel.artistId
                else -> null
            }
        _state.value =
            if (clip.phase == ClipPhase.IDLE && fullModel.active) {
                WebSoundState(ClipPhase.FULL_SONG, fullModel.artistId, fullModel.song, clipsAllowed = clip.clipsAllowed)
            } else {
                clip
            }
    }

    /** False while casting or in Listen Together. */
    fun setClipsAllowed(allowed: Boolean) {
        dispatch(ClipEvent.ClipsAllowed(allowed))
        runFull(FullSongEvent.ClipsAllowed(allowed))
    }

    /**
     * The owner's music started. Only counts when the music really wants to play now: a late report of our own resume
     * must not end the next clip.
     */
    fun onMusicStarted() {
        if (music.wantsToPlay) dispatch(ClipEvent.MusicStarted)
    }

    /**
     * The player received a command from the owner (or from the app on the owner's behalf: sleep timer, pause on mute,
     * the car). The clip's own pause and resume are not the owner's and are ignored.
     */
    fun onOwnerCommand(command: ClipOwnerCommand) {
        if (ownDepth > 0) return
        dispatch(
            when (command) {
                ClipOwnerCommand.PLAY -> ClipEvent.MusicStarted
                ClipOwnerCommand.PAUSE -> ClipEvent.OwnerPaused
                ClipOwnerCommand.MOVE -> ClipEvent.OwnerMoved
            },
        )
    }

    /** Runs a command the clip itself sends to the player, so [onOwnerCommand] does not count it. */
    fun <T> asClip(block: () -> T): T {
        ownDepth++
        try {
            return block()
        } finally {
            ownDepth--
        }
    }

    /** The service is going away: end the clip and leave the music exactly as it is (no burst of sound on the way out). */
    fun shutdown() {
        dispatch(ClipEvent.Shutdown)
        full?.shutdown()
    }

    override fun onReady(token: Long) = dispatch(ClipEvent.Ready(token))

    override fun onEnded(token: Long) = dispatch(ClipEvent.Ended(token))

    override fun onFailed(token: Long) = dispatch(ClipEvent.Failed(token))

    override fun onFailed(
        token: Long,
        errorType: String,
    ) = dispatch(ClipEvent.Failed(token, errorType))

    override fun onFocusLost(token: Long) = dispatch(ClipEvent.FocusLost(token))

    override fun onLookupStarted(token: Long) {
        if (model.state.phase == ClipPhase.LOADING && token == model.token) {
            trace.waiting("stream lookup")
            startLoadTimeout(token, CLIP_WAIT_MAX_MS)
        }
    }

    override fun onLookupFinished(token: Long) {
        if (model.state.phase == ClipPhase.LOADING && token == model.token) {
            trace.waiting("clip player")
            startLoadTimeout(token)
        }
    }

    private fun startLoadTimeout(
        token: Long,
        waitMs: Long = loadTimeoutMs,
    ) {
        timeout?.cancel()
        timeout =
            scope.launch {
                delay(waitMs)
                dispatch(ClipEvent.LoadTimedOut(token))
            }
    }

    private fun dispatch(event: ClipEvent) {
        val wasHolding = model.holdingMusic
        val before = model
        val step = reduceClip(model, event)
        model = step.model
        when (event) {
            is ClipEvent.Play -> {
                if (model.state.phase != ClipPhase.LOADING) {
                    trace.failed(if (!model.state.clipsAllowed) "clips_not_allowed" else "empty_sample")
                }
            }

            is ClipEvent.Ready -> {
                if (before.state.phase == ClipPhase.LOADING && model.state.phase == ClipPhase.PLAYING && event.token == before.token) {
                    trace.ready()
                }
            }

            is ClipEvent.Failed -> {
                if (before.active() && event.token == before.token) {
                    trace.failed(event.errorType ?: "unknown")
                }
            }

            is ClipEvent.LoadTimedOut -> {
                if (before.state.phase == ClipPhase.LOADING && model.state.phase != ClipPhase.LOADING && event.token == before.token) {
                    trace.timedOut()
                }
            }

            else -> {
                Unit
            }
        }
        val givesBack = step.effects.any { it == ClipEffect.ResumeMusic || it == ClipEffect.ResumeAfterMove }
        if (givesBack) {
            startGiveBack()
        } else if (model.holdingMusic) {
            endGiveBack(save = false) // a new clip took the hold
        } else if (event == ClipEvent.OwnerPaused || event == ClipEvent.Shutdown || event == ClipEvent.MusicReplaced) {
            // T87: a Full song starting or returning replaces the music, so an earlier clip's give-back no longer applies.
            endGiveBack(save = event == ClipEvent.OwnerPaused)
        }
        if (model.state.phase != ClipPhase.LOADING) {
            timeout?.cancel()
            timeout = null
        }
        // The state is published before the effects run, so a tap is never drawn after the sound it caused.
        publish()
        for (effect in step.effects) {
            when (effect) {
                ClipEffect.PauseMusic -> {
                    asClip { music.pause() }
                }

                ClipEffect.ResumeMusic -> {
                    asClip { music.resume() }
                }

                ClipEffect.ResumeAfterMove -> {
                    asClip { music.resumeAfterOwnerMove() }
                }

                ClipEffect.StopClip -> {
                    engine.stop()
                }

                is ClipEffect.StartClip -> {
                    // T103. Armed before start so the engine can lengthen it at once while its stream lookup runs.
                    startLoadTimeout(effect.token)
                    engine.start(effect.token, effect.song, effect.startMs, effect.lengthMs)
                }
            }
        }
        if (wasHolding && !model.holdingMusic) onHoldEnded()
    }
}
