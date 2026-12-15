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
) : WebSound,
    ClipEngineEvents {
    private var model = ClipModel()
    private var timeout: Job? = null
    private val _state = MutableStateFlow(model.state)
    override val state: StateFlow<WebSoundState> = _state.asStateFlow()

    init {
        engine.events = this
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

    override fun onReady(token: Long) = dispatch(ClipEvent.Ready(token))

    override fun onEnded(token: Long) = dispatch(ClipEvent.Ended(token))

    override fun onFailed(token: Long) = dispatch(ClipEvent.Failed(token))

    override fun onFocusLost(token: Long) = dispatch(ClipEvent.FocusLost(token))

    private fun dispatch(event: ClipEvent) {
        val step = reduceClip(model, event)
        model = step.model
        if (model.state.phase != ClipPhase.LOADING) {
            timeout?.cancel()
            timeout = null
        }
        // The state is published before the effects run, so a tap is never drawn after the sound it caused.
        _state.value = model.state
        for (effect in step.effects) {
            when (effect) {
                ClipEffect.PauseMusic -> {
                    music.pause()
                }

                ClipEffect.ResumeMusic -> {
                    music.resume()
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
    }
}
