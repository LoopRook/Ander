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

    fun onFocusLost(token: Long)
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
) : WebSound,
    ClipEngineEvents {
    private var model = ClipModel()
    private var timeout: Job? = null
    private var ownDepth = 0
    private var giveBackTimer: Job? = null
    private var giveBack = false
    private val _state = MutableStateFlow(model.state)
    override val state: StateFlow<WebSoundState> = _state.asStateFlow()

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

    override fun fullSong(
        artistId: String,
        song: SongItem,
    ) = Unit // T87

    /** False while casting or in Listen Together. */
    fun setClipsAllowed(allowed: Boolean) = dispatch(ClipEvent.ClipsAllowed(allowed))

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
    fun shutdown() = dispatch(ClipEvent.Shutdown)

    override fun onReady(token: Long) = dispatch(ClipEvent.Ready(token))

    override fun onEnded(token: Long) = dispatch(ClipEvent.Ended(token))

    override fun onFailed(token: Long) = dispatch(ClipEvent.Failed(token))

    override fun onFocusLost(token: Long) = dispatch(ClipEvent.FocusLost(token))

    private fun dispatch(event: ClipEvent) {
        val wasHolding = model.holdingMusic
        val step = reduceClip(model, event)
        model = step.model
        val givesBack = step.effects.any { it == ClipEffect.ResumeMusic || it == ClipEffect.ResumeAfterMove }
        if (givesBack) {
            startGiveBack()
        } else if (model.holdingMusic) {
            endGiveBack(save = false) // a new clip took the hold
        } else if (event == ClipEvent.OwnerPaused || event == ClipEvent.Shutdown) {
            endGiveBack(save = event == ClipEvent.OwnerPaused)
        }
        if (model.state.phase != ClipPhase.LOADING) {
            timeout?.cancel()
            timeout = null
        }
        // The state is published before the effects run, so a tap is never drawn after the sound it caused.
        _state.value = model.state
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
                    engine.start(effect.token, effect.song, effect.startMs, effect.lengthMs)
                    timeout?.cancel()
                    val token = effect.token
                    timeout =
                        scope.launch {
                            delay(loadTimeoutMs)
                            dispatch(ClipEvent.LoadTimedOut(token))
                        }
                }
            }
        }
        if (wasHolding && !model.holdingMusic) onHoldEnded()
    }
}
