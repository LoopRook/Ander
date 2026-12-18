/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the clip player. A second, small ExoPlayer that plays a short piece of a song for "Go somewhere new".
 * It never touches the queue, the current song, the history, the reporters, the media notification or the preload:
 * it only asks for a resource through the service's own lookup and plays it.
 */

package com.metrolist.android.playback.sample

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.android.playback.appMayTakeAudioFocus
import com.metrolist.android.playback.buildMediaSource
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.SeekableMediaSource
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.playback.playbackNormalizationGain
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.ui.metroloop.home.sound.CLIP_IDLE_RELEASE_MS
import com.metrolist.shared.ui.metroloop.home.sound.ClipEngine
import com.metrolist.shared.ui.metroloop.home.sound.ClipEngineEvents
import com.metrolist.shared.ui.metroloop.home.sound.WarmUpFacts
import com.metrolist.shared.ui.metroloop.home.sound.WarmUpGate
import com.metrolist.shared.ui.metroloop.home.sound.clipFade
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CLIP_TICK_MS = 40L

/** T87. One warm-up per app start, whatever happens to the service. */
private val clipWarmGate = WarmUpGate()

/**
 * [resolve] is the service's own lookup (saved file first, then the stream resolver, nothing reported). It returns null
 * when the song cannot be played, for example offline and not saved. [ownerVolume] is the owner's volume, 0..1.
 * Everything runs on the main thread ([scope] is a main scope).
 */
class SamplePlayer(
    context: Context,
    private val scope: CoroutineScope,
    private val resolve: suspend (SongItem) -> PlaybackResource?,
    private val ownerVolume: () -> Float,
    /** T87. The one-time work the first lookup would wait for (see `MusicService.warmClipLookup`). */
    private val warm: suspend (SongItem) -> Unit = {},
    private val warmFacts: () -> WarmUpFacts = { WarmUpFacts(connected = false, metered = false, dataSaverOn = false) },
) : ClipEngine {
    private val context = context.applicationContext
    override var events: ClipEngineEvents? = null

    private var player: ExoPlayer? = null
    private var source: SeekableMediaSource? = null
    private var job: Job? = null
    private var idleRelease: Job? = null

    // The clip now on. Zero means none; every callback checks it, so a late answer for an older clip changes nothing.
    private var activeToken = 0L

    // T103. The clip whose media source is really open in the player; callbacks before it opens belong to the old clip.
    private var openToken = 0L
    private var startMs = 0L
    private var lengthMs = 0L
    private var normalization = 1f

    private val attributes =
        AudioAttributes
            .Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

    override fun start(
        token: Long,
        song: SongItem,
        startMs: Long,
        lengthMs: Long,
    ) {
        endCurrent()
        idleRelease?.cancel()
        activeToken = token
        this.startMs = startMs
        this.lengthMs = lengthMs
        // T103. The stream lookup has its own timeout in the resolver; the clip load timeout only covers opening the player.
        events?.onLookupStarted(token)
        job =
            scope.launch {
                var failureType: String? = null
                val resource =
                    try {
                        resolve(song)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failureType = e::class.simpleName ?: "resolve_error"
                        null
                    }
                if (token != activeToken) return@launch // the owner moved on while the lookup ran: no sound
                if (resource == null) return@launch fail(token, failureType ?: "no_resource")
                events?.onLookupFinished(token)
                try {
                    open(token, resource)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    fail(token, e::class.simpleName ?: "open_error")
                }
            }
    }

    private fun open(
        token: Long,
        resource: PlaybackResource,
    ) {
        val exo = player ?: createPlayer().also { player = it }
        normalization =
            playbackNormalizationGain(
                loudnessDb = resource.loudnessDb,
                enabled = Settings.shared.audioNormalization,
                level = Settings.shared.loudnessLevel,
                perceptualLoudnessDb = resource.perceptualLoudnessDb,
            ).coerceAtMost(1f)
        exo.volume = 0f
        val mediaSource =
            buildMediaSource(
                context = context,
                resource = resource,
                httpClient = GlobalYouTube.client,
                onAudioSourceOpened = { source = it },
            )
        source?.updatePlaybackPosition(startMs)
        openToken = token
        exo.setMediaSource(mediaSource, startMs)
        exo.playWhenReady = true
        exo.prepare()
    }

    private fun createPlayer(): ExoPlayer =
        ExoPlayer
            .Builder(context)
            .setAudioAttributes(attributes, appMayTakeAudioFocus(context))
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                trackSelectionParameters =
                    trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                        .build()
                addListener(listener)
            }

    private val listener =
        object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val token = activeToken
                if (token == 0L || token != openToken) return
                when (playbackState) {
                    Player.STATE_READY -> if (!ticking) beginTicking(token)
                    Player.STATE_ENDED -> finish(token)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val token = activeToken
                if (token != 0L && token == openToken) fail(token, error.errorCodeName)
            }

            override fun onPlayWhenReadyChanged(
                playWhenReady: Boolean,
                reason: Int,
            ) {
                // Only the system takes the sound away (a call, another app, unplugged headphones): we never pause it ourselves
                // while a clip is on.
                val token = activeToken
                if (!playWhenReady && token != 0L && token == openToken) lost(token)
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                val token = activeToken
                if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE && token != 0L && token == openToken) lost(token)
            }
        }

    private var ticking = false

    private fun beginTicking(token: Long) {
        val exo = player ?: return
        ticking = true
        events?.onReady(token)
        job =
            scope.launch {
                var reportedEnd = false
                while (token == activeToken) {
                    val played = exo.currentPosition - startMs
                    if (played >= lengthMs) {
                        if (!reportedEnd) {
                            reportedEnd = true
                            finish(token)
                        }
                        break
                    }
                    exo.volume = (ownerVolume() * normalization * clipFade(played, lengthMs)).coerceIn(0f, 1f)
                    delay(CLIP_TICK_MS)
                }
            }
    }

    private fun finish(token: Long) {
        if (token != activeToken) return
        endCurrent()
        events?.onEnded(token)
    }

    private fun fail(
        token: Long,
        errorType: String,
    ) {
        if (token != activeToken) return
        endCurrent()
        events?.onFailed(token, errorType)
    }

    private fun lost(token: Long) {
        if (token != activeToken) return
        endCurrent()
        events?.onFocusLost(token)
    }

    override fun stop() = endCurrent()

    /**
     * T87. Makes the player and does the warm-up lookup once per app start, with no sound. A clip that starts meanwhile is not
     * delayed by it: it asks for its own lookup, which shares whatever the warm-up already finished.
     */
    override fun warmUp(song: SongItem) {
        if (!clipWarmGate.tryStart(warmFacts(), SystemClock.elapsedRealtime())) return
        if (player == null) player = createPlayer()
        scheduleIdleRelease()
        scope.launch {
            try {
                warm(song)
            } catch (e: CancellationException) {
                clipWarmGate.failed(SystemClock.elapsedRealtime())
                throw e
            } catch (e: Exception) {
                // A failure gives the turn back, but only after the wait (WARM_UP_RETRY_AFTER_MS).
                clipWarmGate.failed(SystemClock.elapsedRealtime())
            }
        }
    }

    override fun positionMs(): Long = if (activeToken == 0L) startMs else player?.currentPosition ?: startMs

    /** Silence first, then the player stops and gives its focus back; the idle timer releases the player later. */
    private fun endCurrent() {
        activeToken = 0L
        openToken = 0L
        ticking = false
        job?.cancel()
        job = null
        player?.let {
            it.volume = 0f
            it.playWhenReady = false
            it.stop()
            it.clearMediaItems()
        }
        source?.let { if (it is SabrInputStream) it.closeAsync() else it.close() }
        source = null
        scheduleIdleRelease()
    }

    private fun scheduleIdleRelease() {
        idleRelease?.cancel()
        if (player == null) return
        val stamp = SystemClock.elapsedRealtime()
        idleRelease =
            scope.launch {
                delay(CLIP_IDLE_RELEASE_MS)
                if (activeToken == 0L && SystemClock.elapsedRealtime() - stamp >= CLIP_IDLE_RELEASE_MS) releasePlayer()
            }
    }

    private fun releasePlayer() {
        player?.removeListener(listener)
        player?.release()
        player = null
    }

    /** The service is going away. */
    fun release() {
        endCurrent()
        idleRelease?.cancel()
        releasePlayer()
    }
}
