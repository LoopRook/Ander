package com.metrolist.android.playback

import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.Player
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.canSwitchToAudioTrack
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.playback.MixingPair
import com.metrolist.shared.playback.MixingTransitionChanges
import com.metrolist.shared.playback.PLAYBACK_FORWARD_PRE_CACHE_COUNT
import com.metrolist.shared.playback.PLAYBACK_PRE_CACHE_DELAY_MS
import com.metrolist.shared.playback.PlaybackCrossfadeController
import com.metrolist.shared.playback.PlaybackCrossfadeSkip
import com.metrolist.shared.playback.SleepTimerController
import com.metrolist.shared.playback.audioQualityOf
import com.metrolist.shared.playback.automix.AUTOMIX_ARM_LEAD_MS
import com.metrolist.shared.playback.automix.AnalysisStore // MetroLoop: Automix
import com.metrolist.shared.playback.automix.Automix
import com.metrolist.shared.playback.automix.AutomixDecision // MetroLoop: Automix
import com.metrolist.shared.playback.automix.AutomixPlan // MetroLoop: Automix
import com.metrolist.shared.playback.automix.AutomixTransition
import com.metrolist.shared.playback.automix.AutomixTransitions // MetroLoop: Automix
import com.metrolist.shared.playback.automix.BeatPhase // MetroLoop: Automix phase B
import com.metrolist.shared.playback.automix.MatchPlayer // MetroLoop: Automix B4
import com.metrolist.shared.playback.automix.MatchStepper // MetroLoop: Automix B4
import com.metrolist.shared.playback.automix.MixTiming // MetroLoop: Automix
import com.metrolist.shared.playback.automix.PhaseLock // MetroLoop: Automix phase B
import com.metrolist.shared.playback.automix.PhaseLockLoop // MetroLoop: Automix phase B
import com.metrolist.shared.playback.automix.PlannedMixWindow // MetroLoop: T12
import com.metrolist.shared.playback.automix.PositionSources // MetroLoop: Automix B4
import com.metrolist.shared.playback.automix.RateEase // MetroLoop: Automix B2
import com.metrolist.shared.playback.automix.StartLatencyTracker // MetroLoop: Automix phase B
import com.metrolist.shared.playback.automix.TrackAnalysis // MetroLoop: Automix
import com.metrolist.shared.playback.automix.plainCrossfadeMixWindow // MetroLoop: T12
import com.metrolist.shared.playback.automix.toMixTiming // MetroLoop: Automix
import com.metrolist.shared.playback.automix.usableForPlanning // MetroLoop: Automix
import com.metrolist.shared.playback.ffmpeg.DirectPlaybackCache
import com.metrolist.shared.playback.isMixingTransition
import com.metrolist.shared.playback.normalizationGain
import com.metrolist.shared.playback.playbackCrossfadeDurationMs
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.playback.songsShareAlbum
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.MixedPlaylists
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.metroLoopMatchesTempo // MetroLoop: Automix phase B
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow // MetroLoop: T12
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

// The coordinator and ExoPlayer must agree on when to use the playlist path instead of ordinary crossfade.
internal fun AndroidPlaybackPlayer.isMixingPair(
    outgoing: SongItem?,
    incoming: SongItem,
): Boolean =
    Automix.isSupported && isMixingTransition(mixingOrigin, isShuffleEnabled, outgoing, incoming) &&
        !AndroidListenTogetherManager.playbackRequired.value && AndroidListenTogetherManager.currentManager?.isInRoom?.value != true

/** Whether [song] can be one side of a blend. */
internal fun AndroidPlaybackPlayer.isMixing(song: SongItem): Boolean = isMixingPair(song, song)

internal class AndroidQueueTransitions(
    private val player: AndroidPlaybackPlayer,
    private val scope: CoroutineScope,
    private val audioCacheManager: AudioCacheManager,
    private val musicVideoResolver: MusicVideoResolver,
    private val queue: AndroidQueueCoordinator,
    private val isCasting: () -> Boolean,
    private val fetchPlaybackResource: suspend (SongItem, Boolean, Boolean) -> PlaybackResource?,
    private val onPreloadFailure: suspend (PlaybackResource, SongItem, Boolean, Throwable) -> Unit,
    private val onAdvance: suspend () -> Unit,
    /** A mixed playlist's saved transition and stored analyses for a pair. */
    private val mixingPair: suspend (
        playlistId: String,
        from: SongItem,
        to: SongItem,
    ) -> MixingPair? = { _, _, _ -> null },
    private val episodeResumePosition: suspend (SongItem, Long) -> Long,
    // MetroLoop: Automix. The analysis cache and a signal for each stored analysis; both optional so tests and desktop can omit them.
    private val analysisStore: AnalysisStore? = null,
    private val analysisStored: Flow<String> = emptyFlow(),
) {
    companion object {
        private const val TAG = "MusicService"
        private const val NEXT_RENDER_WAIT_TIMEOUT_MS = 5_000L
        private const val NEXT_TRACK_PRELOAD_MAX_ATTEMPTS = 3
        private const val NEXT_TRACK_PRELOAD_RETRY_DELAY_MS = 5_000L
        const val AUTOMIX_TAG = "Automix"
    }

    /** The grids a tempo-matched plan was made from, kept for the phase lock; tied to the pair of tracks of the plan. */
    private class MatchGrids(
        val trackId: String,
        val nextTrackId: String,
        val outgoing: TrackAnalysis,
        val incoming: TrackAnalysis,
    ) {
        fun isFor(
            currentId: String?,
            nextId: String?,
        ): Boolean = currentId == trackId && nextId == nextTrackId
    }

    private data class ForwardPreCacheKey(
        val sessionId: Long,
        val instanceId: Long,
        val upcomingIds: List<String>,
        val cacheSize: Int,
        val clientMode: String,
        val audioQuality: String,
    )

    private data class ForwardPreCacheSettings(
        val cacheSize: Int,
        val clientMode: String,
        val audioQuality: String,
    )

    private var nextTrackPreloadJob: Job? = null
    private var nextTrackPreloadToken: AndroidPlaybackPlayer.PlaybackPreloadToken? = null
    private val nextTrackPreloadResourceState = MutableStateFlow<PlaybackResource?>(null)
    private var nextTrackPreloadResource: PlaybackResource?
        get() = nextTrackPreloadResourceState.value
        set(value) {
            nextTrackPreloadResourceState.value = value
        }
    private var nextTrackPreloadSong: SongItem? = null
    private var nextTrackPreloadSourceSong: SongItem? = null
    private var nextTrackPreloadExpectedInstanceId = 0L
    private var nextTrackPreloadAudioQuality: String? = null
    private var nextTrackPreloadAttempt: NextTrackPreloadAttempt? = null

    /** An attempt whose blend went wrong mid-swap, so preparing it again keeps to the plain preload. */
    private var plainOnlyAttempt: NextTrackPreloadAttempt? = null
    private var lostPreload: NextTrackPreloadAttempt? = null
    private var lostPreloadCount = 0
    private val nextTrackPreloadInvalidation = MutableStateFlow(0L)
    private var crossfadeJob: Job? = null
    var isCrossfading = false
        private set
    private val crossfadeCompletionGuard = CrossfadeCompletionGuard()
    private val crossfadeController = PlaybackCrossfadeController<SongItem>()
    private var crossfadeFramesActive = false
    private var crossfadeSkip: PlaybackCrossfadeSkip? = null
    val crossfadeState: StateFlow<AndroidCrossfadeState?> = crossfadeController.state

    // MetroLoop: T12 the span of the current song in which the next one is mixed in, for the progress bar marker.
    // Plain crossfade publishes [duration - fade, duration]; Automix will publish its own plan here later.
    private val plannedMixWindowState = MutableStateFlow<PlannedMixWindow?>(null)
    val plannedMixWindow: StateFlow<PlannedMixWindow?> = plannedMixWindowState.asStateFlow()

    // MetroLoop: Automix. The latest plan for the current -> next transition (null while Automix is off or nothing is queued
    // next), a counter bumped for every stored analysis so the plan is made again with it, and the last plan line logged.
    private val automixPlanState = MutableStateFlow<AutomixPlan?>(null)
    private val analysisArrivals = MutableStateFlow(0)
    private val automixSeekEpoch = MutableStateFlow(0) // bumped by every seek, so a plan made before it is made again
    private var seekProbePositionMs = 0L
    private var seekProbeAtMs = 0L
    private var seekProbePlaying = false
    private var lastAutomixPlanLine: String? = null
    private var lastAutomixSkipLine: String? = null

    // MetroLoop: Automix phase B. The two beat grids behind the current plan (only for a tempo-matched plan), the measured time
    // from the start command to the first rendered audio of the incoming track, the job that eases the speed back to 1.0 after
    // a matched mix, and the window a missed mix was already replanned for (one replan each, never a loop).
    private var automixGrids: MatchGrids? = null
    private val startLatency = StartLatencyTracker()
    private var rateEaseJob: Job? = null

    // MetroLoop: Automix B2. The speed the running ease-back has reached (1 when none runs), so a matched mix that starts during it
    // takes the outgoing track's speed from there instead of jumping to 1.
    private var easingRate = 1f

    // MetroLoop: Automix B2. True while a matched mix has moved the outgoing track off its own speed (the meeting tempo).
    private var outgoingMoved = false
    private var missedWindowKey: String? = null
    private var armedAutomix: ArmedAutomix? = null

    val unclippedDurationMs: Long get() = armedAutomix?.originalDurationMs ?: player.duration.value
    val hasStartedMix: Boolean
        get() =
            armedAutomix?.let {
                player.isPreloadedPlaybackActive(it.token) && player.getRealtimePositionMs() >= it.transition.fadeStartMs
            } == true

    private val queuePreCacheScheduler = QueuePreCacheScheduler(scope)
    private val deferredSabrCacheSongs = linkedMapOf<String, SongItem>()
    private val pendingAutomaticCacheSongs = linkedMapOf<String, SongItem>()
    private val cacheRetryPolicy = CacheRetryPolicy(SystemClock::elapsedRealtime)
    private var cacheQueueSessionId: Long? = null
    private var preCacheJob: Job? = null

    fun observe(sleepTimer: SleepTimerController) {
        player.consumePreloadedNext = {
            // Before the mix starts, a skip plays the next song from its beginning rather than where the mix leaves it.
            val automix = armedAutomix
            if (automix != null && player.getRealtimePositionMs() < automix.transition.fadeStartMs) {
                false
            } else {
                consumePreloadedNext(player.currentPlaybackInstanceId)
            }
        }
        player.skipDuringCrossfade = ::finishCrossfadeForSkip
        // MetroLoop: T81. The skip-latency log says whether the next track was ready, still loading, or not started.
        SkipLatencyLog.setPreloadProbe {
            val token = nextTrackPreloadToken
            when {
                token != null && player.isPreloadedPlaybackActive(token) -> PreloadState.READY
                nextTrackPreloadJob?.isActive == true || token != null -> PreloadState.IN_FLIGHT
                else -> PreloadState.NONE
            }
        }

        scope.launch {
            nextTrackPreloadTriggers(
                playbackPosition = player.currentPosition,
                currentMediaItemIndex = player.currentMediaItemIndex,
                songQueue = player.songQueue,
                repeatMode = queue.repeatMode,
                invalidation = nextTrackPreloadInvalidation,
                currentPlaybackInstanceId = { player.currentPlaybackInstanceId },
                hasMore = { queue.playlistPage?.hasMore == true },
                stopAfterCurrentSong = { sleepTimer.isStopAfterCurrentSong },
                isPreloadedTargetActive = { instanceId, nextVideoId ->
                    val token = nextTrackPreloadToken
                    token != null && token.queueSongId == nextVideoId &&
                        nextTrackPreloadExpectedInstanceId == instanceId &&
                        player.isPreloadedPlaybackActive(token)
                },
            ).collectLatest { trigger ->
                val attempt = nextTrackPreloadAttempt
                if (!isCrossfading && attempt != null &&
                    (attempt.currentPlaybackInstanceId != trigger.currentPlaybackInstanceId || attempt.nextVideoId != trigger.nextVideoId)
                ) {
                    cancelNextTrackPreload()
                } else if (trigger.shouldPreload && trigger.nextVideoId != null) {
                    if (!trigger.hasValidPreload) {
                        while (isCrossfading) delay(CROSSFADE_UPDATE_INTERVAL_MS.milliseconds)
                        // A lost blend is prepared again. A lost plain preload gets a bounded number of retries.
                        nextTrackPreloadToken?.let { token ->
                            if (player.isPreloadedPlaybackActive(token)) return@collectLatest
                            val lostMix = armedAutomix != null
                            cancelNextTrackPreload(resetAttempt = lostMix, reason = "the preload was lost")
                            if (!lostMix && allowLostPreloadRetry(trigger)) delay(NEXT_TRACK_PRELOAD_RETRY_DELAY_MS.milliseconds)
                        }
                        delay(NEXT_TRACK_PRELOAD_SETTLE_DELAY_MS.milliseconds)
                        scheduleNextTrackPreload(trigger)
                    }
                } else if (nextTrackPreloadToken != null || nextTrackPreloadJob?.isActive == true) {
                    // A restart of the same song can make a late blend playable again.
                    val keepMix =
                        nextTrackPreloadSourceSong?.let { isMixing(player.currentSong.value, it) } == true &&
                            (trigger.hasValidPreload || nextTrackPreloadJob?.isActive == true) &&
                            shouldPreloadNextTrack(
                                Long.MAX_VALUE,
                                trigger.nextVideoId,
                                queue.repeatMode.value,
                                sleepTimer.isStopAfterCurrentSong,
                            )
                    if (!keepMix) cancelNextTrackPreload()
                }
            }
        }

        // MetroLoop: T81. On cellular the next track's stream address is looked up a moment into the current track, so a skip
        // before the full preload is ready does not wait for the lookup.
        scope.launch {
            nextStreamWarmTargets(
                playbackPosition = player.currentPosition,
                currentMediaItemIndex = player.currentMediaItemIndex,
                songQueue = player.songQueue,
                repeatMode = queue.repeatMode,
                network = PlaybackNetworkStateStore.state.map { WarmNetwork(it.connected, it.isCellular) }.distinctUntilChanged(),
                currentPlaybackInstanceId = { player.currentPlaybackInstanceId },
                hasMore = { queue.playlistPage?.hasMore == true },
                stopAfterCurrentSong = { sleepTimer.isStopAfterCurrentSong },
            ).collectLatest { target -> if (target != null) warmNextStream(target) }
        }

        scope.launch {
            combine(
                player.currentPosition,
                player.duration,
                player.isPlaying,
            ) { position, duration, isPlaying ->
                Triple(position, duration, isPlaying)
            }.collect { (position, duration, isPlaying) ->
                // MetroLoop: Automix has priority over crossfade; with it on, the crossfade decision below never runs.
                if (Settings.shared.metroLoopAutomix) {
                    noteAutomixSeek(position, isPlaying)
                    maybeStartAutomixMix(position, duration, isPlaying, sleepTimer)
                    return@collect
                }
                armedAutomix?.let { automix ->
                    val transition = automix.transition
                    if (!player.isPreloadedPlaybackActive(automix.token)) {
                        cancelNextTrackPreload(reason = "the player dropped the splice")
                    } else if (position >= transition.fadeStartMs) {
                        if (crossfadeController.state.value == null) {
                            crossfadeController.start(automix.nextSong, player.currentSong.value, isMix = true)
                        }
                        crossfadeController.update(transition.progressAt(position))
                    } else {
                        crossfadeController.cancel()
                    }
                    return@collect
                }
                val songs = player.songQueue.value
                val next =
                    nextQueuedIndex(
                        songs.size,
                        player.currentMediaItemIndex.value,
                        queue.repeatMode.value,
                        queue.playlistPage?.hasMore == true,
                    )?.let(songs::getOrNull)
                        ?: return@collect
                val current = player.currentSong.value
                val isGapless =
                    Settings.shared.crossfadeGapless && songsShareAlbum(current, next)
                val crossfadeDurationMs =
                    playbackCrossfadeDurationMs(
                        enabled = Settings.shared.crossfadeEnabled,
                        preserveSameAlbumGapless = Settings.shared.crossfadeGapless,
                        sameAlbum = isGapless,
                        configuredDurationMs = (Settings.shared.crossfadeDuration * 1_000f).toLong().coerceAtLeast(1_000L),
                        outgoingDurationMs = duration,
                        incomingDurationMs = next.duration?.takeIf { it > 0L }?.times(1_000L) ?: duration,
                    )
                if (
                    shouldStartAndroidCrossfade(
                        playbackPositionMs = position,
                        durationMs = duration,
                        crossfadeDurationMs = crossfadeDurationMs,
                        isPlaying = isPlaying,
                        crossfadeEnabled = Settings.shared.crossfadeEnabled && !isMixing(current, next),
                        // A new fade waits for the previous outgoing tail so it is not cut off.
                        isCrossfading = isCrossfading || player.fadingOutSongId.value != null,
                        repeatMode = queue.repeatMode.value,
                        isGapless = isGapless,
                        stopAfterCurrentSong = sleepTimer.isStopAfterCurrentSong,
                    )
                ) {
                    startAndroidCrossfade()
                }
            }
        }

        // MetroLoop: T12 the mix window follows every input of the crossfade decision, not only position ticks,
        // so toggling crossfade, changing its length, the repeat mode or the queue also updates a paused player.
        scope.launch {
            combine(
                listOf(
                    player.duration,
                    player.currentSong,
                    player.songQueue,
                    player.currentMediaItemIndex,
                    queue.repeatMode,
                    sleepTimer.state.map { it.stopAfterCurrentSong },
                    snapshotFlow {
                        Triple(Settings.shared.crossfadeEnabled, Settings.shared.crossfadeDuration, Settings.shared.crossfadeGapless)
                    },
                    snapshotFlow { Settings.shared.metroLoopAutomix }, // MetroLoop: Automix
                    automixPlanState, // MetroLoop: Automix
                ),
            ) { }.collect { updatePlannedMixWindow(sleepTimer) }
        }

        // MetroLoop: Automix plans the transition again whenever one of its inputs changes (a skip, a queue edit, a new
        // duration, a setting, an analysis that just arrived), never on a position tick.
        scope.launch {
            // Only an analysis of the current or the next track can change this plan; the queue ahead is analysed too.
            analysisStored.collect { id ->
                if (id == player.currentSong.value?.id || id == automixNextSong()?.id) analysisArrivals.value++
            }
        }
        scope.launch {
            combine(
                listOf(
                    player.duration,
                    player.currentSong,
                    player.songQueue,
                    player.currentMediaItemIndex,
                    queue.repeatMode,
                    sleepTimer.state.map { it.stopAfterCurrentSong },
                    snapshotFlow {
                        Triple(
                            Settings.shared.metroLoopAutomix,
                            Settings.shared.crossfadeGapless,
                            Settings.shared.metroLoopMatchesTempo,
                        )
                    },
                    analysisArrivals,
                    automixSeekEpoch,
                ),
            ) { }.collectLatest { replanAutomix() }
        }

        // MetroLoop: Automix parks the preloaded incoming track at its planned cue as soon as both exist.
        scope.launch {
            combine(
                automixPlanState,
                nextTrackPreloadResourceState,
                sleepTimer.state.map { it.stopAfterCurrentSong },
                queue.repeatMode,
            ) { _, _, _, _ -> }.collect { applyAutomixHold(sleepTimer) }
        }

        scope.launch {
            combine(
                player.currentMediaItemIndex,
                player.songQueue,
                player.currentPlaybackResource,
                player.playbackStateFlow,
                nextTrackPreloadResourceState,
            ) { currentIndex, queue, resource, playbackState, preloaded ->
                val currentSongId = queue.getOrNull(currentIndex)?.id
                listOf(resource?.videoId, currentSongId, playbackState, preloaded?.videoId)
            }.combine(queue.repeatMode) { targets, repeat -> targets to repeat }
                .distinctUntilChanged()
                .collect { scheduleQueuePreCache(queue.queueSessionId) }
        }

        scope.launch {
            var previousFadingOutSongId: String? = null
            player.fadingOutSongId.collect { songId ->
                if (songId == null && previousFadingOutSongId != null) scheduleQueuePreCache(queue.queueSessionId)
                previousFadingOutSongId = songId
            }
        }

        scope.launch {
            combine(player.isPlaying, player.currentSong) { playing, song -> playing to song }
                .distinctUntilChanged()
                .collect { (playing, _) -> if (playing) scheduleQueuePreCache(queue.queueSessionId) }
        }

        scope.launch {
            snapshotFlow {
                listOf(
                    Settings.shared.videoViewerVisible,
                    Settings.shared.crossfadeEnabled,
                    Settings.shared.crossfadeGapless,
                    Settings.shared.metroLoopAutomix, // MetroLoop: Automix
                )
            }.distinctUntilChanged()
                .collect { cancelNextTrackPreload(reason = "a playback setting changed") }
        }

        scope.launch {
            combine(
                snapshotFlow { player.mixingOrigin?.let(MixedPlaylists::isMixed) == true },
                player.shuffleEnabled,
                AndroidListenTogetherManager.playbackRequired,
            ) { mixed, shuffled, room -> mixed to (mixed && !shuffled && !room) }
                .distinctUntilChanged()
                .drop(1)
                .collect { (_, eligible) ->
                    if (isCrossfading) return@collect
                    // The player cancels a changed occurrence. Let an unchanged audible pair finish.
                    if (hasStartedMix && !AndroidListenTogetherManager.playbackRequired.value) return@collect
                    val gapless =
                        !Settings.shared.crossfadeEnabled ||
                            (Settings.shared.crossfadeGapless && songsShareAlbum(player.currentSong.value, nextTrackPreloadSourceSong))
                    if (!eligible && gapless && armedAutomix == null &&
                        nextTrackPreloadToken?.let(player::isPreloadedPlaybackActive) == true
                    ) {
                        // Stop the render but keep the ordinary source already queued at zero.
                        nextTrackPreloadJob?.cancel()
                        nextTrackPreloadJob = null
                    } else {
                        cancelNextTrackPreload(reason = "Mix eligibility changed")
                    }
                }
        }

        scope.launch {
            snapshotFlow { Settings.shared.maxSongCacheSize }
                .distinctUntilChanged()
                .collect { cacheSize ->
                    // Captures that fit the new limit stay, so the song that plays still fills and reaches the cache.
                    withContext(Dispatchers.IO) {
                        if (cacheSize == 0) {
                            DirectPlaybackCache.clear()
                        } else {
                            DirectPlaybackCache.retainWithin(playbackCaptureBudgetBytes(cacheSize))
                        }
                    }
                    audioCacheManager.sabrPlaybackCache.clear()
                    if (cacheSize == 0) {
                        preCacheJob?.cancel()
                        preCacheJob = null
                        deferredSabrCacheSongs.clear()
                        pendingAutomaticCacheSongs.clear()
                        cancelSongCache()
                    } else {
                        scheduleQueuePreCache(queue.queueSessionId)
                    }
                }
        }

        // Pre-cache up to two upcoming audio tracks independently of renderer preload, including repeat-all wraps and queue moves.
        scope.launch {
            combine(
                combine(player.currentPosition, player.isPlaying) { pos, playing -> playing && pos >= PLAYBACK_PRE_CACHE_DELAY_MS },
                player.currentMediaItemIndex,
                player.songQueue,
                queue.repeatMode,
                PlaybackNetworkStateStore.state.map { it.connected },
            ) { reached, currentIndex, songs, repeatMode, connected ->
                val upcomingIds =
                    if (!reached || !connected) {
                        emptyList()
                    } else {
                        upcomingPreCacheSongs(
                            queue = songs,
                            currentIndex = currentIndex,
                            repeatMode = repeatMode,
                            hasMore = queue.playlistPage?.hasMore == true,
                            maxCount = PLAYBACK_FORWARD_PRE_CACHE_COUNT,
                        ).map { it.id }
                    }
                ForwardPreCacheKey(
                    sessionId = queue.queueSessionId,
                    instanceId = player.currentPlaybackInstanceId,
                    upcomingIds = upcomingIds,
                    cacheSize = Settings.shared.maxSongCacheSize,
                    clientMode = Settings.shared.devtoolsPlaybackClient,
                    audioQuality = Settings.shared.audioQuality,
                )
            }.combine(
                snapshotFlow {
                    ForwardPreCacheSettings(
                        cacheSize = Settings.shared.maxSongCacheSize,
                        clientMode = Settings.shared.devtoolsPlaybackClient,
                        audioQuality = Settings.shared.audioQuality,
                    )
                },
            ) { key, settings ->
                key.copy(
                    cacheSize = settings.cacheSize,
                    clientMode = settings.clientMode,
                    audioQuality = settings.audioQuality,
                )
            }.distinctUntilChanged()
                .collect { key ->
                    if (key.upcomingIds.isEmpty()) {
                        preCacheJob?.cancel()
                        preCacheJob = null
                    } else {
                        scheduleForwardPreCache(key.sessionId, key.instanceId, nextTrackPreloadResource, key.audioQuality)
                    }
                }
        }

        // Fetches the rest of the current stream once playback passes 1/3 of the song, so skipped tracks are not cached needlessly.
        scope.launch {
            combine(
                player.currentPlaybackResource,
                PlaybackNetworkStateStore.state.map { it.connected },
            ) { resource, connected -> cacheableAudioResource(resource)?.takeIf { connected && it.isDirectFile } }
                .distinctUntilChanged()
                .collectLatest { resource ->
                    if (resource == null) return@collectLatest
                    combine(
                        player.isPlaying,
                        player.currentPosition,
                        player.duration,
                    ) { isPlaying, positionMs, durationMs ->
                        val thresholdMs =
                            if (durationMs > 0L) {
                                durationMs / 3L
                            } else {
                                (Settings.shared.historyDuration * 1_000L).toLong()
                            }
                        isPlaying && positionMs >= thresholdMs
                    }.first { it }
                    withContext(Dispatchers.IO) { DirectPlaybackCache.complete(resource) }
                }
        }
    }

    // MetroLoop: T12 the marker follows the same rules that decide whether a crossfade happens.
    private fun updatePlannedMixWindow(sleepTimer: SleepTimerController) {
        val songs = player.songQueue.value
        val duration = player.duration.value
        val current = player.currentSong.value
        val repeatMode = queue.repeatMode.value
        val next =
            nextQueuedIndex(songs.size, player.currentMediaItemIndex.value, repeatMode, queue.playlistPage?.hasMore == true)
                ?.let(songs::getOrNull)
        if (Settings.shared.metroLoopAutomix) {
            // MetroLoop: Automix publishes the planner's window, or none while its plan is missing or for other tracks, or when
            // no mix can happen (the repeat-all wrap is never preloaded).
            plannedMixWindowState.value =
                AutomixTransitions.plannedWindow(
                    automixOn = true,
                    crossfadeWindow = null,
                    stopAfterCurrentSong = sleepTimer.isStopAfterCurrentSong,
                    repeatOne = repeatMode == Player.REPEAT_MODE_ONE,
                    currentId = current?.id,
                    nextId = automixNextSong()?.id,
                    plan = automixPlanState.value,
                )
            return
        }
        if (next == null || current == null || sleepTimer.isStopAfterCurrentSong || repeatMode == Player.REPEAT_MODE_ONE) {
            plannedMixWindowState.value = null
            return
        }
        val crossfadeDurationMs =
            playbackCrossfadeDurationMs(
                enabled = Settings.shared.crossfadeEnabled,
                preserveSameAlbumGapless = Settings.shared.crossfadeGapless,
                sameAlbum = Settings.shared.crossfadeGapless && songsShareAlbum(current, next),
                configuredDurationMs = (Settings.shared.crossfadeDuration * 1_000f).toLong().coerceAtLeast(1_000L),
                outgoingDurationMs = duration,
                incomingDurationMs = next.duration?.times(1_000L) ?: duration,
            )
        plannedMixWindowState.value = plainCrossfadeMixWindow(current.id, duration, crossfadeDurationMs)
    }

    // ---- MetroLoop: Automix -------------------------------------------------------------------------------------------------

    /** The song Automix mixes into: the one right after the current song, which is the one the preload prepares. */
    private fun automixNextSong(): SongItem? {
        val songs = player.songQueue.value
        val currentIndex = player.currentMediaItemIndex.value
        return nextQueuedIndex(songs.size, currentIndex, queue.repeatMode.value, queue.playlistPage?.hasMore == true)
            ?.takeIf { AutomixTransitions.nextIsPreloadable(currentIndex, it) }
            ?.let(songs::getOrNull)
    }

    /** A jump of the position that playing cannot explain is a seek: the plan is made again from the new position. */
    private fun noteAutomixSeek(
        positionMs: Long,
        isPlaying: Boolean,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (AutomixTransitions.isSeek(seekProbePositionMs, seekProbeAtMs, seekProbePlaying, positionMs, now)) {
            automixSeekEpoch.value++
        }
        seekProbePositionMs = positionMs
        seekProbeAtMs = now
        seekProbePlaying = isPlaying
    }

    /** Why a mix whose window is open could not start, for the log the owner reads. */
    private fun automixWaitReason(): String =
        when {
            AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked ->
                "remote or guest playback"
            nextTrackPreloadToken == null || nextTrackPreloadResource == null -> "next track not preloaded"
            nextTrackPreloadExpectedInstanceId != player.currentPlaybackInstanceId -> "preload belongs to another playback"
            !isPreloadedPlaybackModeCurrent() -> "playback mode changed"
            else -> "not ready"
        }

    private suspend fun storedAnalysis(
        trackId: String,
        durationMs: Long,
    ): TrackAnalysis? {
        val stored =
            try {
                analysisStore?.get(trackId, durationMs)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.tag(AUTOMIX_TAG).w(error, "analysis read failed id=%s; planning without it", trackId)
                null
            }
        return stored.usableForPlanning()
    }

    /** Makes the plan for the transition out of the current track; a missing analysis gives the planner's fallback path. */
    private suspend fun replanAutomix() {
        if (!Settings.shared.metroLoopAutomix) {
            automixPlanState.value = null
            automixGrids = null
            lastAutomixPlanLine = null
            return
        }
        val current = player.currentSong.value
        // With repeat-one the song that follows is the current one again; the planner names that reason (and the log shows it).
        val repeatOne = queue.repeatMode.value == Player.REPEAT_MODE_ONE
        val next = automixNextSong() ?: current?.takeIf { repeatOne }
        if (current == null || next == null) {
            automixPlanState.value = null
            automixGrids = null
            player.setAutomixPollLead(AutomixTransitions.FINE_POLL_LEAD_MS)
            return
        }
        val durationMs = player.duration.value
        val currentAnalysis = storedAnalysis(current.id, durationMs)
        val nextAnalysis = storedAnalysis(next.id, (next.duration ?: 0L).coerceAtLeast(0L) * 1_000L)
        // Another change may have arrived while the cache was read; it plans again, so this plan is dropped.
        if (player.currentSong.value?.id != current.id || (automixNextSong() ?: current.takeIf { repeatOne })?.id != next.id) return
        val matchTempo = Settings.shared.metroLoopMatchesTempo
        val plan =
            AutomixTransitions.plan(
                current = current,
                currentDurationMs = durationMs,
                next = next,
                currentAnalysis = currentAnalysis,
                nextAnalysis = nextAnalysis,
                positionMs = player.currentPosition.value,
                repeatOne = repeatOne,
                sameAlbumGapless = Settings.shared.crossfadeGapless && songsShareAlbum(current, next),
                matchTempo = matchTempo,
            )
        automixGrids =
            if (plan.match?.isMatched == true && currentAnalysis != null && nextAnalysis != null) {
                MatchGrids(plan.trackId, plan.nextTrackId, currentAnalysis, nextAnalysis)
            } else {
                null
            }
        automixPlanState.value = plan
        // The fine position poll has to start before the window opens, however early the plan puts it.
        player.setAutomixPollLead(AutomixTransitions.pollLeadMs(durationMs, plan.toMixTiming()?.startMs))
        val line = AutomixTransitions.describe(plan, currentAnalysis != null, nextAnalysis != null)
        if (line != lastAutomixPlanLine) {
            lastAutomixPlanLine = line
            Timber.tag(AUTOMIX_TAG).i("%s", line)
        }
    }

    /**
     * Parks the preloaded incoming track at the planned cue, or lets it go when the plan no longer wants that. With
     * stop-after-song on nothing will mix, so the preload itself is dropped and no second player stays parked.
     */
    private fun applyAutomixHold(sleepTimer: SleepTimerController) {
        if (!Settings.shared.metroLoopAutomix || isCrossfading) return
        val token = nextTrackPreloadToken ?: return
        if (sleepTimer.isStopAfterCurrentSong) {
            cancelNextTrackPreload()
            return
        }
        val decision =
            AutomixTransitions.decide(
                automixOn = true,
                stopAfterCurrentSong = false,
                repeatOne = queue.repeatMode.value == Player.REPEAT_MODE_ONE,
                currentId = player.currentSong.value?.id,
                nextId = token.queueSongId,
                plan = automixPlanState.value,
            )
        val timing = (decision as? AutomixDecision.Mix)?.timing
        if (timing != null && timing.cueMs > 0L && player.isPreloadedPlaybackActive(token)) {
            player.holdNextPlaybackAtStart(timing.cueMs)
            Timber.tag(AUTOMIX_TAG).d("hold incoming=%s at cue=%d", token.queueSongId, timing.cueMs)
        } else {
            player.releaseNextPlaybackHold()
        }
    }

    /** Starts the planned mix when the position is inside its window, and for no other reason. */
    private fun maybeStartAutomixMix(
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        sleepTimer: SleepTimerController,
    ) {
        if (!isPlaying || isCrossfading) return
        val decision =
            AutomixTransitions.decide(
                automixOn = true,
                stopAfterCurrentSong = sleepTimer.isStopAfterCurrentSong,
                repeatOne = queue.repeatMode.value == Player.REPEAT_MODE_ONE,
                currentId = player.currentSong.value?.id,
                nextId = automixNextSong()?.id,
                plan = automixPlanState.value,
            )
        if (decision is AutomixDecision.NoMix) {
            if (durationMs > 0L && durationMs - positionMs <= AutomixTransitions.FINE_POLL_LEAD_MS) {
                val line = "no mix cur=${player.currentSong.value?.id} why=${decision.why}"
                if (line != lastAutomixSkipLine) {
                    lastAutomixSkipLine = line
                    Timber.tag(AUTOMIX_TAG).i("%s", line)
                }
            }
            return
        }
        val timing = (decision as? AutomixDecision.Mix)?.timing ?: return
        if (!timing.shouldStartAt(positionMs)) {
            // Coarse background polling can step over a whole window without the seek detector seeing a jump: plan again once
            // from the real position (the planner then places a late mix), never twice for the same window.
            if (AutomixTransitions.windowMissed(timing, positionMs, durationMs)) {
                val key = "${timing.trackId}>${timing.nextTrackId}@${timing.endMs}"
                if (key != missedWindowKey) {
                    missedWindowKey = key
                    Timber
                        .tag(
                            AUTOMIX_TAG,
                        ).i("window missed cur=%s pos=%d end=%d; planning again", timing.trackId, positionMs, timing.endMs)
                    automixSeekEpoch.value++
                }
            }
            return
        }
        startAndroidCrossfade(timing)
        if (!isCrossfading) {
            // The window is open but the next track is not ready (or the mode changed); the next tick tries again.
            val line = "mix waiting cur=${timing.trackId} next=${timing.nextTrackId} (${automixWaitReason()})"
            if (line != lastAutomixSkipLine) {
                lastAutomixSkipLine = line
                Timber.tag(AUTOMIX_TAG).w("%s", line)
            }
        }
    }

    /**
     * MetroLoop: T81. Looks up the next track's stream address and keeps nothing: the resolver remembers it for the skip. Does
     * nothing for a track that plays from a download or the audio cache.
     */
    private suspend fun warmNextStream(target: NextStreamWarmTarget) {
        if (AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        if (player.currentPlaybackInstanceId != target.currentPlaybackInstanceId) return
        val nextSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == target.nextVideoId } ?: return
        if (nextSong.isLocal || nextSong.id.startsWith("local_")) return
        val sourceSong = SongMetadataState.apply(nextSong)
        val wantVideo =
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
            )
        val startedAtMs = SystemClock.elapsedRealtime()
        // The same choices as the preload below (which song, from the device or not), so the lookup is for the song that will play.
        val outcome =
            warmNextStreamFor(
                sourceSong = sourceSong,
                isOnDevice = { song ->
                    // A video wanted for a video song or podcast ignores the saved audio, as fetchPlaybackResource does.
                    val savedAudioIgnored = wantVideo && (song.isVideoSong || song.isPodcast)
                    !savedAudioIgnored && audioCacheManager.getCachedPlaybackResource(song, touch = false) != null
                },
                select = {
                    resolveAndroidAudioTrackSelection(
                        sourceSong = sourceSong,
                        positionMs = 0L,
                        wantVideo = wantVideo,
                        allowCounterpartLookup =
                            canSwapToAudioCounterpart(
                                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
                                networkConnected = PlaybackNetworkStateStore.current.connected,
                                remotePlaybackActive = AndroidDeviceConnect.manager.remote.isActive,
                                guestPlaybackLocked = AndroidListenTogetherManager.isGuestPlaybackLocked,
                            ),
                        isCounterpartAllowed = { !BlockedContent.isBlocked(it) },
                        resolveMusicTrack = musicVideoResolver::resolveMusicTrack,
                    ).song
                },
                lookup = { song -> fetchPlaybackResource(song, wantVideo, false) != null },
            )
        Timber
            .tag(SkipLatencyLog.TAG)
            .d("next stream warm-up outcome=%s ms=%d", outcome, SystemClock.elapsedRealtime() - startedAtMs)
    }

    /** Allows a bounded number of new attempts after the player dropped a prepared track, for example when its stream failed. */
    private fun allowLostPreloadRetry(trigger: NextTrackPreloadTrigger): Boolean {
        val lost = nextTrackPreloadAttempt ?: return false
        // Another song or playback instance gets its own attempt.
        if (lost.currentPlaybackInstanceId != trigger.currentPlaybackInstanceId || lost.nextVideoId != trigger.nextVideoId) return false
        lostPreloadCount = if (lostPreload == lost) lostPreloadCount + 1 else 1
        lostPreload = lost
        if (lostPreloadCount > NEXT_TRACK_PRELOAD_MAX_ATTEMPTS) return false
        nextTrackPreloadAttempt = null
        return true
    }

    fun scheduleNextTrackPreload(trigger: NextTrackPreloadTrigger) {
        if (trigger.invalidationGeneration != nextTrackPreloadInvalidation.value) return
        if (isCasting() && player.mixingOrigin?.let(MixedPlaylists::isMixed) == true) return
        if (AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val nextVideoId = trigger.nextVideoId ?: return
        val preloadToken = nextTrackPreloadToken
        if (
            preloadToken?.queueSongId == trigger.nextVideoId &&
            nextTrackPreloadExpectedInstanceId == trigger.currentPlaybackInstanceId &&
            player.isPreloadedPlaybackActive(preloadToken)
        ) {
            return
        }
        val sessionId = queue.queueSessionId
        val currentVideoId = player.currentPlaybackResource.value?.videoId ?: return
        val nextSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == trigger.nextVideoId } ?: return
        if (SoundProof.matches(nextSong)) return
        val sourceSong = SongMetadataState.apply(nextSong)
        val wantNextVideo =
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
            )
        val attempt = NextTrackPreloadAttempt(trigger.currentPlaybackInstanceId, nextSong.id, wantNextVideo)
        if (nextTrackPreloadAttempt == attempt) return
        cancelNextTrackPreload(resetAttempt = false)
        nextTrackPreloadAttempt = attempt
        nextTrackPreloadJob =
            scope.launch {
                var attempts = 0
                while (isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo)) {
                    if (prepareNextTrack(sessionId, trigger, currentVideoId, nextSong, sourceSong, wantNextVideo, attempt)) return@launch
                    if (++attempts == NEXT_TRACK_PRELOAD_MAX_ATTEMPTS) return@launch
                    delay(NEXT_TRACK_PRELOAD_RETRY_DELAY_MS.milliseconds)
                    PlaybackNetworkStateStore.state.first { it.connected }
                }
            }
    }

    /**
     * Returns whether the attempt is settled; false means that preparing the track failed and can be retried.
     * For a Mix pair it stays active to replace the preload with the blend and to follow later edits.
     */
    private suspend fun prepareNextTrack(
        sessionId: Long,
        trigger: NextTrackPreloadTrigger,
        currentVideoId: String,
        nextSong: SongItem,
        sourceSong: SongItem,
        wantNextVideo: Boolean,
        attempt: NextTrackPreloadAttempt,
    ): Boolean {
        val preloadAudioQuality = Settings.shared.audioQuality
        val cachedAudio =
            if (!wantNextVideo && sourceSong.canSwitchToAudioTrack) {
                audioCacheManager.getCachedPlaybackResource(sourceSong)
            } else {
                null
            }
        val selection =
            resolveAndroidAudioTrackSelection(
                sourceSong = sourceSong,
                positionMs = 0L,
                wantVideo = wantNextVideo,
                cachedAudio = cachedAudio,
                allowCounterpartLookup =
                    canSwapToAudioCounterpart(
                        videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
                        networkConnected = PlaybackNetworkStateStore.current.connected,
                        // The shared queue must keep its track IDs, so a session target plays each entry as queued.
                        remotePlaybackActive = AndroidDeviceConnect.manager.remote.isActive,
                        guestPlaybackLocked = AndroidListenTogetherManager.isGuestPlaybackLocked,
                        mixed = player.isMixing(sourceSong),
                    ),
                isCounterpartAllowed = { !BlockedContent.isBlocked(it) && !SoundProof.matches(it) },
                resolveMusicTrack = musicVideoResolver::resolveMusicTrack,
            )
        var playbackSong = selection.song
        var playbackPositionMs = selection.positionMs
        var resource = selection.cachedAudio ?: fetchPlaybackResource(playbackSong, wantNextVideo, false)
        if (resource == null && playbackSong.id != nextSong.id) {
            playbackSong = sourceSong
            playbackPositionMs = 0L
            resource = cachedAudio ?: fetchPlaybackResource(playbackSong, wantNextVideo, false)
        }
        if (resource == null) return false
        if (!isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo)) return true
        if (playbackSong.isPodcast && episodeResumePosition(playbackSong, resource.durationSeconds?.times(1000L) ?: 0L) > 0L) {
            return true
        }

        suspend fun prepare(
            prepared: PlaybackResource,
            positionMs: Long,
            mixSource: File? = null,
        ) = player.prepareNextTrack(
            resource = prepared,
            expectedCurrentPlaybackInstanceId = trigger.currentPlaybackInstanceId,
            expectedCurrentVideoId = currentVideoId,
            startPaused = true,
            queueSongId = nextSong.id,
            positionMs = positionMs,
            playbackSong = playbackSong,
            sourceSong = sourceSong,
            mixSource = mixSource,
            onFailure = preloadFailureHandler(prepared, playbackSong, wantNextVideo),
        )

        var token = prepare(resource, playbackPositionMs)
        if (token == null && playbackSong.id != nextSong.id) {
            playbackSong = sourceSong
            playbackPositionMs = 0L
            resource = cachedAudio ?: fetchPlaybackResource(playbackSong, wantNextVideo, false) ?: return false
            token = prepare(resource, playbackPositionMs)
        }
        val preparedToken = token ?: return false
        if (!isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo)) {
            if (player.isPreloadedPlaybackActive(preparedToken)) player.cancelNext()
            return true
        }
        nextTrackPreloadToken = preparedToken
        nextTrackPreloadResource = resource
        nextTrackPreloadSong = playbackSong
        nextTrackPreloadSourceSong = sourceSong
        nextTrackPreloadExpectedInstanceId = trigger.currentPlaybackInstanceId
        nextTrackPreloadAudioQuality = preloadAudioQuality.takeIf { it == Settings.shared.audioQuality }
        if (wantNextVideo || playbackPositionMs != 0L || !isMixing(player.currentSong.value, nextSong)) return true
        val origin = queue.mixingOrigin ?: return true
        val from = player.songQueue.value.getOrNull(player.currentMediaItemIndex.value) ?: return true
        // Never apply playlist edits or beat times to a different recording.
        if (currentVideoId != (from.originalQueueItemId ?: from.id) ||
            resource.videoId != (nextSong.originalQueueItemId ?: nextSong.id)
        ) {
            Timber.tag(AUTOMIX_TAG).d("Mix skipped for %s: %s -> %s plays other recordings", nextSong.id, currentVideoId, resource.videoId)
            return true
        }
        val edits = MixingTransitionChanges.forPair(origin, from.id, nextSong.id, includeCurrent = attempt != plainOnlyAttempt)

        fun gainRatio() = resource.normalizationGain() / player.currentPlaybackResource.value.normalizationGain()

        val gains =
            snapshotFlow { Settings.shared.audioNormalization to Settings.shared.loudnessLevel }
                .combine(player.currentPlaybackResource) { _, _ -> gainRatio() }
                .distinctUntilChanged()
        edits.combine(gains) { _, gain -> gain }.collectLatest { gain ->
            fun isCurrentMix() =
                isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo) &&
                    isMixing(player.currentSong.value, nextSong) && origin == player.mixingOrigin && gain == gainRatio()

            try {
                // The sink can already have written the mix ahead of the playback head.
                armedAutomix?.let { armed ->
                    player.currentPosition.first { player.canArmAutomixSplice(armed.transition, AUTOMIX_ARM_LEAD_MS) }
                }
                if (!isCurrentMix()) return@collectLatest
                // The ordinary preload is still a valid gapless fallback.
                if (armedAutomix != null || nextTrackPreloadToken == null) {
                    endAutomix("the transition or normalization changed")
                    nextTrackPreloadToken = null
                    nextTrackPreloadToken = prepare(resource, playbackPositionMs) ?: return@collectLatest
                }
                // Keep the gapless preload until the replacement PCM is ready.
                var mixSource: File? = null
                val transition =
                    Automix.renderForQueue(
                        current = player.currentPlaybackResource.value,
                        next = resource,
                        pair = { mixingPair(origin, from, nextSong) },
                        outgoingFile = { current ->
                            player.currentSong.value?.let {
                                audioCacheManager.automixSourceFile(it, current)
                            }
                        },
                        incomingFile = {
                            audioCacheManager
                                .automixSourceFile(nextTrackPreloadSong ?: nextSong, resource, forPlayer = true)
                                .also { mixSource = it }
                        },
                        playbackPosition = player.currentPosition,
                        positionMs = player::getRealtimePositionMs,
                        isCurrent = ::isCurrentMix,
                        lead = AUTOMIX_ARM_LEAD_MS,
                        outputSampleRate = { player.automixSpliceSampleRate },
                    ) ?: return@collectLatest
                if (!isCurrentMix() || !player.canArmAutomixSplice(transition, AUTOMIX_ARM_LEAD_MS)) return@collectLatest
                val mixToken = prepare(resource, transition.nextStartMs, mixSource)
                val originalDurationMs = player.duration.value
                if (mixToken != null && isCurrentMix() && player.armAutomixSplice(mixToken, transition)) {
                    nextTrackPreloadToken = mixToken
                    armedAutomix = ArmedAutomix(mixToken, transition, playbackSong, originalDurationMs)
                    Timber.tag(AUTOMIX_TAG).d("Armed %s -> %s, blend at %d", currentVideoId, nextSong.id, transition.fadeStartMs)
                } else {
                    nextTrackPreloadToken = null
                    nextTrackPreloadToken = prepare(resource, playbackPositionMs)
                }
            } finally {
                // Failed with nothing preloaded: let a new trigger prepare the plain preload again.
                if (nextTrackPreloadToken == null && currentCoroutineContext().isActive && nextTrackPreloadAttempt == attempt) {
                    plainOnlyAttempt = attempt
                    nextTrackPreloadAttempt = null
                    nextTrackPreloadInvalidation.value++
                    nextTrackPreloadJob?.cancel()
                }
            }
        }
        return true
    }

    private fun isMixing(
        outgoing: SongItem?,
        incoming: SongItem,
    ): Boolean = player.isMixingPair(outgoing, incoming) && !isCasting()

    /** Forgets the armed splice; the player drops the splice itself with its preload. */
    private fun endAutomix(disarmReason: String? = null) {
        if (armedAutomix == null) return
        disarmReason?.let { Timber.tag(AUTOMIX_TAG).d("Disarmed: %s", it) }
        armedAutomix = null
        crossfadeController.cancel()
    }

    private fun scheduleForwardPreCache(
        sessionId: Long,
        expectedInstanceId: Long,
        preloadedNextResource: PlaybackResource?,
        audioQualitySetting: String = Settings.shared.audioQuality,
    ) {
        preCacheJob?.cancel()
        preCacheJob = null
        if (Settings.shared.maxSongCacheSize == 0 || !PlaybackNetworkStateStore.current.connected) return
        if (Settings.shared.devtoolsPlaybackClient != PlaybackClientCatalog.AUTOMATIC_ID &&
            Settings.shared.devtoolsPlaybackClient != PlaybackClientCatalog.SABR_FIRST_ID
        ) {
            return
        }
        if (AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val upcoming =
            upcomingPreCacheSongs(
                queue = player.songQueue.value,
                currentIndex = player.currentMediaItemIndex.value,
                repeatMode = queue.repeatMode.value,
                hasMore = queue.playlistPage?.hasMore == true,
                maxCount = PLAYBACK_FORWARD_PRE_CACHE_COUNT,
            )
        if (upcoming.isEmpty()) return
        val quality = audioQualityOf(audioQualitySetting)
        val preloadedQueueSongId = nextTrackPreloadToken?.queueSongId
        val preloadedAudioQuality = nextTrackPreloadAudioQuality
        preCacheJob =
            scope.launch(Dispatchers.IO) {
                for ((index, candidate) in upcoming.withIndex()) {
                    if (sessionId != queue.queueSessionId || player.currentPlaybackInstanceId != expectedInstanceId ||
                        Settings.shared.audioQuality != audioQualitySetting
                    ) {
                        return@launch
                    }
                    if (!PlaybackNetworkStateStore.current.connected || Settings.shared.maxSongCacheSize == 0) return@launch
                    if (BlockedContent.isBlocked(candidate) ||
                        audioCacheManager.isDownloaded(candidate.id, readSpanProbe = true) ||
                        audioCacheManager.isCached(candidate.id, readSpanProbe = true)
                    ) {
                        continue
                    }
                    val resource =
                        if (index == 0 && preloadedNextResource != null &&
                            preloadedAudioQuality == audioQualitySetting &&
                            (preloadedNextResource.videoId == candidate.id || preloadedQueueSongId == candidate.id)
                        ) {
                            preloadedNextResource
                        } else {
                            fetchPlaybackResource(candidate, false, true)
                        } ?: continue
                    if (sessionId != queue.queueSessionId || player.currentPlaybackInstanceId != expectedInstanceId ||
                        Settings.shared.audioQuality != audioQualitySetting
                    ) {
                        return@launch
                    }
                    audioCacheManager.prefetchPlayback(resource, audioQuality = quality)
                }
            }
    }

    private fun preloadFailureHandler(
        resource: PlaybackResource,
        song: SongItem,
        wantVideo: Boolean,
    ): (Throwable) -> Unit =
        { error ->
            scope.launch(Dispatchers.IO) { onPreloadFailure(resource, song, wantVideo, error) }
        }

    fun invalidateMixForCast() {
        if (armedAutomix != null || (!isCrossfading && player.mixingOrigin?.let(MixedPlaylists::isMixed) == true)) {
            cancelNextTrackPreload(reason = "Cast ownership changed")
        }
    }

    fun cancelNextTrackPreload(
        resetAttempt: Boolean = true,
        reason: String = "the queue or playback changed",
    ) {
        nextTrackPreloadJob?.cancel()
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadSong = null
        nextTrackPreloadSourceSong = null
        nextTrackPreloadExpectedInstanceId = 0L
        nextTrackPreloadAudioQuality = null
        if (resetAttempt) {
            nextTrackPreloadAttempt = null
            plainOnlyAttempt = null
            nextTrackPreloadInvalidation.value++
        }
        endAutomix(reason)
        player.cancelNext()
    }

    /**
     * Runs the crossfade into the preloaded next track. With [mix] (Automix) the fade, the incoming cue and the gains come from
     * the plan instead of the crossfade settings; without it this is the ordinary crossfade, unchanged.
     */
    fun startAndroidCrossfade(mix: MixTiming? = null) {
        if (AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val token = nextTrackPreloadToken ?: return
        val resource = nextTrackPreloadResource ?: return
        val expectedInstanceId = nextTrackPreloadExpectedInstanceId
        if (player.currentSong.value == null) return
        val nextSong = nextTrackPreloadSong ?: player.songQueue.value.firstOrNull { it.id == token.queueSongId } ?: return
        if (expectedInstanceId != player.currentPlaybackInstanceId) return
        // MetroLoop: Automix. A plan made for other tracks never drives the engine (the queue was edited, a skip happened).
        if (mix != null && !mix.isFor(player.currentSong.value?.id, token.queueSongId)) return
        if (!isPreloadedPlaybackModeCurrent()) {
            cancelNextTrackPreload()
            return
        }
        isCrossfading = true
        crossfadeFramesActive = false
        crossfadeSkip = null
        crossfadeCompletionGuard.arm(expectedInstanceId)
        crossfadeJob?.cancel()
        val matchRun = mix?.let { matchRunFor(it, token.queueSongId) }
        crossfadeJob =
            scope.launch {
                // MetroLoop: Automix parks the incoming track at its cue; it starts below, once the player is started. A matched
                // mix holds it a little further on: where it would have been after the measured start latency, so its beat meets
                // the outgoing one when the audio really begins.
                // The start latency is measured from here: the seek to the pre-rolled cue and the start call are part of it.
                val latencyStartedAtMs = SystemClock.elapsedRealtime()
                val usedLatencyMs = startLatency.estimateMs()
                val outgoingAtPreRollMs = player.getRealtimePositionMs()
                // The pre-roll without the planner's limit: when the limit cuts it, the settled error is the cut, not the latency.
                val unclampedHoldMs =
                    matchRun?.let {
                        BeatPhase.preRolledCueMs(
                            cueMs = mix?.cueMs ?: 0L,
                            plannedStartMs = mix?.startMs ?: 0L,
                            outgoingPositionMs = outgoingAtPreRollMs,
                            startLatencyMs = usedLatencyMs,
                            rate = it.baseRate,
                            userSpeed = player.playbackSpeed.value,
                        )
                    } ?: 0L
                val holdMs =
                    when {
                        mix == null -> {
                            0L
                        }

                        matchRun == null -> {
                            mix.cueMs
                        }

                        else -> {
                            BeatPhase.preRolledCueMs(
                                cueMs = mix.cueMs,
                                plannedStartMs = mix.startMs,
                                outgoingPositionMs = outgoingAtPreRollMs,
                                startLatencyMs = usedLatencyMs,
                                rate = matchRun.baseRate,
                                userSpeed = player.playbackSpeed.value,
                                limitMs = matchRun.cueLimitMs(mix.endMs - mix.startMs),
                            )
                        }
                    }
                val preRollClamped = matchRun != null && holdMs < unclampedHoldMs
                if (matchRun != null) player.setNextPlaybackRate(matchRun.initialIncomingRate)
                if (mix != null && holdMs > 0L) player.holdNextPlaybackAtStart(holdMs)
                if (!isPreloadedPlaybackModeCurrent() || !player.startNextPlayback()) {
                    if (matchRun != null) abandonMatch()
                    val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    crossfadeCompletionGuard.clear()
                    cancelNextTrackPreload(resetAttempt = false)
                    isCrossfading = false
                    if (mix != null) Timber.tag(AUTOMIX_TAG).w("mix aborted: next player did not start cur=%s", mix.trackId)
                    if (advanceAfterAbort) onAdvance()
                    return@launch
                }
                if (mix != null && holdMs > 0L) player.resumeNextPlayback()
                val mixStartedAtMs = SystemClock.elapsedRealtime()
                val endPositionMs = player.duration.value
                val renderWaitStartedAt = SystemClock.elapsedRealtime()
                while (
                    isActive && isPreloadedPlaybackModeCurrent() && player.isPreloadedPlaybackActive(token) &&
                    !player.isNextPlaybackRendering &&
                    SystemClock.elapsedRealtime() - renderWaitStartedAt < NEXT_RENDER_WAIT_TIMEOUT_MS
                ) {
                    delay(CROSSFADE_UPDATE_INTERVAL_MS.milliseconds)
                }
                if (!isPreloadedPlaybackModeCurrent() || !player.isPreloadedPlaybackActive(token) || !player.isNextPlaybackRendering) {
                    if (matchRun != null) abandonMatch()
                    val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    crossfadeCompletionGuard.clear()
                    cancelNextTrackPreload()
                    isCrossfading = false
                    crossfadeJob = null
                    if (mix != null) {
                        Timber.tag(AUTOMIX_TAG).w("mix aborted: incoming did not render cur=%s next=%s", mix.trackId, mix.nextTrackId)
                    }
                    if (advanceAfterAbort) onAdvance()
                    return@launch
                }
                val startPositionMs = player.getRealtimePositionMs()
                val renderedAfterMs = SystemClock.elapsedRealtime() - latencyStartedAtMs
                // MetroLoop: Automix. The fade begins where the incoming track actually started rendering (the planned start, or
                // later when it was slow or the mix began inside the window), so the gains never jump.
                // A start past the planned end still ramps over a short span (never a jump to the end of the fade).
                val fadeWindow = mix?.fadeWindowFrom(startPositionMs, endPositionMs)
                val fadeStartMs = fadeWindow?.startMs ?: startPositionMs
                val fadeEndMs = fadeWindow?.endMs ?: endPositionMs
                if (mix != null) {
                    Timber.tag(AUTOMIX_TAG).i(
                        "mix start cur=%s next=%s reason=%s plannedStart=%d plannedEnd=%d outgoingPos=%d renderLatencyMs=%d " +
                            "incomingPos=%d cue=%d fadeMs=%d late=%b curve=%s/%s",
                        mix.trackId,
                        mix.nextTrackId,
                        mix.reason,
                        mix.startMs,
                        mix.endMs,
                        startPositionMs,
                        SystemClock.elapsedRealtime() - mixStartedAtMs,
                        player.nextPlaybackPositionMs,
                        mix.cueMs,
                        fadeEndMs - fadeStartMs,
                        startPositionMs >= mix.endMs,
                        mix.curve.riseShape,
                        mix.curve.fallShape,
                    )
                    if (matchRun != null) {
                        val startSources = player.automixPositionSources()
                        Timber.tag(AUTOMIX_TAG).i(
                            "match start rate=%.4f outgoingRate=%.4f octave=%.1f bpm=%.1f->%.1f holdMs=%d startLatencyMs=%d " +
                                "beatOffsetMs=%s bars=%d " +
                                "preRoll(cue=%d outAtPreRoll=%d behind=%d renderedAfterMs=%d incStepMs=%d clamped=%b unclampedHold=%d) " +
                                "source=%s/%s outLatencyMs=%s incLatencyMs=%s outRoute=%s incRoute=%s",
                            matchRun.baseRate,
                            matchRun.outgoingTarget,
                            matchRun.octave,
                            matchRun.outgoingBpm,
                            matchRun.incomingBpm,
                            holdMs,
                            usedLatencyMs,
                            matchRun.offsetNow(player)?.let { "%.1f".format(it) } ?: "n/a",
                            matchRun.longBlendBars,
                            mix.cueMs,
                            outgoingAtPreRollMs,
                            outgoingAtPreRollMs - mix.startMs,
                            renderedAfterMs,
                            player.nextPlaybackPositionMs - holdMs,
                            preRollClamped,
                            unclampedHoldMs,
                            startSources.outgoing,
                            startSources.incoming,
                            startSources.outgoingLatencyMs ?: "n/a",
                            startSources.incomingLatencyMs ?: "n/a",
                            startSources.outgoingRouteType ?: "n/a",
                            startSources.incomingRouteType ?: "n/a",
                        )
                    }
                }
                var maxGainStep = 0f
                var maxGainStepAtProgress = 0f
                var skippedAtProgress = -1f
                var lastGain = 0f
                var progress = if (crossfadeCompletionGuard.hasConsumedCompletion) 1f else 0f
                // The incoming song becomes current once it is audible; the outgoing player only fades out.
                // Podcast SponsorBlock skips seek the current episode, which would cut the fade short, so a fade from or into
                // an episode keeps the swap at the fade's end.
                // MetroLoop: Automix. A planned mix keeps the swap at its end: its gain curve, tempo nudge and logs run in the
                // frames below with the incoming track still the next one (T128).
                val earlyPromotion =
                    mix == null &&
                        player.canFadeOutAfterPromotion &&
                        player.currentSong.value?.isPodcast != true &&
                        !nextSong.isPodcast &&
                        expectedInstanceId == player.currentPlaybackInstanceId
                // MetroLoop: T81 the early promotion changes the song here, so it is tagged as a crossfade before the swap.
                if (earlyPromotion) SkipLatencyLog.noteCommandIfNone(ItemChangeCause.CROSSFADE)
                if (earlyPromotion &&
                    player.swapToPreloadedQueueNext(
                        token,
                        resource,
                        preloadedQueueSongForPromotion(),
                        transitionGain = playbackCrossfadeGains(progress).second,
                        fadeOutEndPositionMs = endPositionMs,
                    )
                ) {
                    crossfadeCompletionGuard.discardConsumedCompletion()
                    nextTrackPreloadJob?.cancel()
                    nextTrackPreloadJob = null
                    nextTrackPreloadToken = null
                    nextTrackPreloadResource = null
                    nextTrackPreloadSong = null
                    nextTrackPreloadSourceSong = null
                    nextTrackPreloadExpectedInstanceId = 0L
                    nextTrackPreloadAttempt = null
                    isCrossfading = false
                    crossfadeJob = null
                    return@launch
                }
                crossfadeController.start(
                    nextSong = nextSong,
                    outgoingSong = player.currentSong.value,
                    positionMs = player.nextPlaybackPositionMs,
                    durationMs = player.nextPlaybackDurationMs,
                )
                val playbackActive =
                    combine(player.wantsPlaybackState, player.isPlaying, player.playbackStateFlow) { requested, playing, state ->
                        requested && (playing || state == Player.STATE_ENDED)
                    }
                crossfadeFramesActive = true
                runCrossfadeFrames(playbackActive) {
                    if (AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked) {
                        cancelAndroidCrossfade()
                        cancelNextTrackPreload()
                        return@launch
                    }
                    if (!isPreloadedPlaybackModeCurrent() || !player.isPreloadedPlaybackActive(token)) {
                        val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                        if (matchRun != null) abandonMatch()
                        player.setTransitionVolume(100f)
                        crossfadeFramesActive = false
                        crossfadeController.cancel()
                        crossfadeCompletionGuard.clear()
                        cancelNextTrackPreload()
                        isCrossfading = false
                        crossfadeJob = null
                        if (advanceAfterAbort) onAdvance()
                        return@launch
                    }
                    progress =
                        maxOf(
                            progress,
                            playbackCrossfadeProgress(
                                fadeStartMs,
                                fadeEndMs,
                                player.getRealtimePositionMs(),
                                outgoingHasEnded = crossfadeCompletionGuard.hasConsumedCompletion,
                            ),
                        )
                    crossfadeSkip?.let {
                        if (skippedAtProgress < 0f) {
                            // B3 log: the B2 test had three mixes that ended early with a large gain step and nothing to say why.
                            skippedAtProgress = progress
                            if (mix != null) {
                                Timber.tag(AUTOMIX_TAG).i(
                                    "mix skip requested progress=%.2f elapsedMs=%d",
                                    progress,
                                    SystemClock.elapsedRealtime() - mixStartedAtMs,
                                )
                            }
                        }
                        progress =
                            maxOf(
                                progress,
                                it.progress(player.nextPlaybackPositionMs, playing = true, clockSpeed = player.playbackSpeed.value),
                            )
                    }
                    // MetroLoop: Automix shapes the gains with the plan's curve and headroom; the progress (and the skip ramp) is shared.
                    // MetroLoop: Automix B4. While the nudge corrects the beat the incoming gain is held at -14 dB (never above -12 dB
                    // or past 25% of the blend before the correction is over); a skip ramps the gains on purpose and is never held.
                    val nowMs = SystemClock.elapsedRealtime()
                    val incomingCap = if (matchRun != null && crossfadeSkip == null) matchRun.incomingCap(nowMs, progress) else 1f
                    val (outgoingGain, incomingGain) =
                        mix?.gainsAt(progress, incomingCap)?.let { it.outgoing to it.incoming } ?: playbackCrossfadeGains(progress)
                    // A skip ramps the gains on purpose, so only the planned fade is held to the step bound.
                    if (mix != null && crossfadeSkip == null) {
                        if (abs(incomingGain - lastGain) > maxGainStep) maxGainStepAtProgress = progress
                        maxGainStep = maxOf(maxGainStep, abs(incomingGain - lastGain))
                        lastGain = incomingGain
                    }
                    // MetroLoop: Automix phase B3 keeps the two beats together by nudging the incoming speed.
                    // MetroLoop: Automix B4. A skip stops a running nudge; its burst rate then goes back to the base before the skip
                    // ramp is heard.
                    if (matchRun != null && crossfadeSkip != null) matchRun.onSkip(nowMs)
                    if (matchRun != null && crossfadeSkip != null && matchRun.unwinding) {
                        matchRun.step(nowMs, progress, incomingGain)
                    }
                    if (matchRun != null && crossfadeSkip == null) {
                        if (matchRun.step(nowMs, progress, incomingGain)) outgoingMoved = true
                        // B3: the first settled error says how far the pre-roll was off; the next mix pre-rolls with that.
                        matchRun.takeSettledError()?.let { settled ->
                            // Only a pre-roll the limit did not cut calibrates, and one mix moves the estimate by at most 80 ms: the
                            // latency varies from mix to mix, so this is a prior; the lock does the rest on every mix.
                            val calibration = startLatency.calibrate(usedLatencyMs, settled, player.playbackSpeed.value, preRollClamped)
                            Timber.tag(AUTOMIX_TAG).i(
                                "latency calibrated usedMs=%d settledErrorMs=%.1f inferredLatencyMs=%s recordedMs=%s preRollClamped=%b " +
                                    "nextEstimateMs=%d",
                                usedLatencyMs,
                                settled,
                                calibration?.inferredMs?.toString() ?: "n/a",
                                calibration?.recordedMs?.toString() ?: "skipped",
                                preRollClamped,
                                startLatency.estimateMs(),
                            )
                        }
                    }
                    // MetroLoop: Automix. The plan's gains reach the per-track PCM fade upstream added (T128); without a plan this is
                    // upstream's ordinary curve.
                    val planGains =
                        mix?.let { plan ->
                            { p: Float -> plan.gainsAt(p.coerceIn(0f, 1f), incomingCap).let { it.outgoing to it.incoming } }
                        }
                    player.setCrossfadeProgress(progress, fadeEndMs - fadeStartMs, planGains)
                    crossfadeController.update(
                        progress = progress,
                        positionMs = player.nextPlaybackPositionMs,
                        durationMs = player.nextPlaybackDurationMs,
                    )
                    progress < 1f
                }
                crossfadeController.complete()
                crossfadeFramesActive = false
                crossfadeSkip = null
                var advanceAfterAbort = false
                // MetroLoop: Automix phase B. An ease-back still running from an earlier mix belongs to the outgoing track, which is
                // dropped at the swap; stop it first so it cannot touch the incoming one, and give the outgoing track its own
                // speed back if the swap does not happen (B2: also when this mix moved the outgoing track to the meeting tempo).
                val easingOutgoing = rateEaseJob != null || outgoingMoved
                rateEaseJob?.cancel()
                rateEaseJob = null
                easingRate = 1f
                SkipLatencyLog.noteCommandIfNone(if (mix != null) ItemChangeCause.AUTOMIX else ItemChangeCause.CROSSFADE) // MetroLoop: T81
                if (
                    expectedInstanceId == player.currentPlaybackInstanceId && isPreloadedPlaybackModeCurrent() &&
                    player.swapToPreloadedQueueNext(token, resource, preloadedQueueSongForPromotion())
                ) {
                    crossfadeCompletionGuard.discardConsumedCompletion()
                    nextTrackPreloadJob?.cancel()
                    nextTrackPreloadJob = null
                    nextTrackPreloadToken = null
                    nextTrackPreloadResource = null
                    nextTrackPreloadSong = null
                    nextTrackPreloadSourceSong = null
                    nextTrackPreloadExpectedInstanceId = 0L
                    nextTrackPreloadAttempt = null
                    if (mix != null) {
                        Timber.tag(AUTOMIX_TAG).i(
                            "mix done cur=%s next=%s incomingPos=%d maxGainStep=%.4f atProgress=%.2f elapsedMs=%d plannedMs=%d ended=%s",
                            mix.trackId,
                            mix.nextTrackId,
                            player.currentPosition.value,
                            maxGainStep,
                            maxGainStepAtProgress,
                            SystemClock.elapsedRealtime() - mixStartedAtMs,
                            fadeEndMs - fadeStartMs,
                            if (skippedAtProgress >= 0f) "skipped@%.2f".format(skippedAtProgress) else "completed",
                        )
                    }
                    if (matchRun != null) {
                        Timber.tag(AUTOMIX_TAG).i("match done %s", matchRun.summary())
                        // The outgoing track (and its speed) left with the swap.
                        outgoingMoved = false
                        easeRateBack(matchRun.incomingRate, matchRun.backMs(player.playbackSpeed.value))
                    }
                } else {
                    crossfadeController.cancel()
                    advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    // MetroLoop: Automix phase B. The speeds go back; upstream (T128) no longer resets the gains here.
                    if (matchRun != null) player.setNextPlaybackRate(1f)
                    if (easingOutgoing) player.setPrimaryPlaybackRate(1f)
                    outgoingMoved = false
                    cancelNextTrackPreload(resetAttempt = false)
                    if (mix != null) Timber.tag(AUTOMIX_TAG).w("mix ended without a swap cur=%s next=%s", mix.trackId, mix.nextTrackId)
                    if (!advanceAfterAbort && expectedInstanceId == player.currentPlaybackInstanceId) player.skipToNext()
                }
                isCrossfading = false
                crossfadeJob = null
                if (advanceAfterAbort) onAdvance()
            }
    }

    // Skipping during an audible fade finishes it quickly and keeps the incoming track playing instead of restarting it.
    private fun finishCrossfadeForSkip(): Boolean {
        // B3: a skip before the first frame (the hold, the start, the render wait) has no ramp to finish; it is logged here so
        // that a mix which ends early always says why.
        if (isCrossfading && !crossfadeFramesActive) Timber.tag(AUTOMIX_TAG).i("mix skip requested before the first frame (setup)")
        val state = crossfadeController.state.value ?: return false
        if (!crossfadeFramesActive || crossfadeJob?.isActive != true || !player.isPlaying.value || state.progress >= 1f) return false
        // The incoming position only advances while audio plays, so pauses and late frames cannot skew the skip ramp.
        if (crossfadeSkip == null) crossfadeSkip = PlaybackCrossfadeSkip(state.progress, player.nextPlaybackPositionMs)
        return true
    }

    /** The phase-lock state of a tempo-matched mix about to start, or null when it should run as a plain planned mix. */
    private fun matchRunFor(
        mix: MixTiming,
        nextId: String,
    ): MatchRun? {
        val match = mix.match?.takeIf { it.isMatched } ?: return null
        val grids = automixGrids?.takeIf { it.isFor(mix.trackId, nextId) } ?: return null
        val outBeats = grids.outgoing.beatTimesMs()
        val incBeats = grids.incoming.beatTimesMs()
        if (outBeats.size < 2 || incBeats.size < 2 || match.beatMs <= 0.0) return null
        // B2: an ease-back still running from the previous mix hands its speed over: the outgoing track starts from where it
        // is and moves to the meeting tempo (never a jump to 1).
        val outgoingStart = if (rateEaseJob != null) easingRate else 1f
        rateEaseJob?.cancel()
        rateEaseJob = null
        easingRate = 1f
        return MatchRun(
            match.incomingRate,
            match.outgoingRate,
            match.octave,
            match.outgoingBpm,
            match.incomingBpm,
            match.longBlendBars,
            PhaseLockLoop(
                match.incomingRate,
                outBeats,
                incBeats,
                match.beatMs,
                outgoingTarget = match.outgoingRate,
                outgoingRampMs = RateEase.outgoingRampMs(mix.endMs - mix.startMs),
                outgoingStart = outgoingStart,
                horizonMs = PhaseLock.horizonFor(mix.endMs - mix.startMs),
                // MetroLoop: Automix B4. A fast, measured correction while the incoming track is held quiet; the slow lock keeps it
                // afterwards.
                nudgeEnabled = true,
                blendMs = mix.endMs - mix.startMs,
            ),
            grids.incoming,
            player,
        )
    }

    /**
     * The running state of one matched mix: the pure phase-lock loop plus what the log needs. Rates are applied to the next
     * player only; they stay within 0.9..1.1 of the user's own speed. The loop is [PhaseLockLoop] (tested with a fake clock);
     * this class only feeds it the two playing positions and applies the rate it returns.
     */
    private class MatchRun(
        val baseRate: Float,
        val outgoingTarget: Float,
        val octave: Double,
        val outgoingBpm: Double,
        val incomingBpm: Double,
        val longBlendBars: Int,
        private val loop: PhaseLockLoop,
        private val incoming: TrackAnalysis,
        private val player: AndroidPlaybackPlayer,
    ) {
        // MetroLoop: Automix B4 fix round. The frame step lives in shared code (MatchStepper), tested there with a fake player.
        private val stepper =
            MatchStepper(
                loop,
                object : MatchPlayer {
                    override val outgoingPositionMs: Long get() = player.getRealtimePositionMs()
                    override val incomingPositionMs: Long get() = player.nextPlaybackPositionMs

                    override fun positionSources(): PositionSources = player.automixPositionSources()

                    override fun setIncomingRate(rate: Float) = player.setNextPlaybackRate(rate)

                    override fun setOutgoingRate(rate: Float) = player.setPrimaryPlaybackRate(rate)
                },
                info = { Timber.tag(AUTOMIX_TAG).i(it) },
                debug = { Timber.tag(AUTOMIX_TAG).d(it) },
            )
        val incomingRate: Float get() = loop.incomingRate
        val initialIncomingRate: Float get() = loop.initialIncomingRate

        /** How long the incoming song, once it is the only one, takes to return to its own speed (see [RateEase.backMs]). */
        fun backMs(userSpeed: Float): Long = RateEase.backMs(incoming.beats?.intervalMs?.toDouble() ?: 0.0, loop.incomingRate, userSpeed)

        /** How far into the incoming track the pre-rolled cue may go (see [BeatPhase.cueLimitMs]). */
        fun cueLimitMs(fadeMs: Long): Long = BeatPhase.cueLimitMs(incoming, fadeMs, baseRate)

        fun offsetNow(player: AndroidPlaybackPlayer): Double? = loop.errorNow(player.getRealtimePositionMs(), player.nextPlaybackPositionMs)

        private var skipLogged = false

        /**
         * The first settled phase error of this mix, once, for the start-latency calibration; never from a mix whose settled
         * samples came from untrusted sources (second review M9, [MatchStepper.takeCalibrationError]).
         */
        fun takeSettledError(): Double? {
            if (!skipLogged && stepper.calibrationSkipped) {
                skipLogged = true
                Timber.tag(AUTOMIX_TAG).i("latency not calibrated reason=untrusted-source settledErrorMs=%.1f", loop.settledErrorMs)
            }
            return stepper.takeCalibrationError()
        }

        /** One frame; true when the outgoing track is now off its own speed (so the caller knows to give it back). */
        fun step(
            nowMs: Long,
            progress: Float,
            incomingGain: Float,
        ): Boolean = stepper.step(nowMs, progress, incomingGain)

        /** The incoming gain the plan's curve may not exceed now (see [PhaseLockLoop.incomingCap]). */
        fun incomingCap(
            nowMs: Long,
            progress: Float,
        ): Float = loop.incomingCap(nowMs, progress)

        /** A skip: stops a running nudge. */
        fun onSkip(nowMs: Long) = loop.abortNudge(nowMs)

        /** True while a stopped nudge's rate is still going back to the base. */
        val unwinding: Boolean get() = loop.unwinding

        fun summary(): String = loop.summary()
    }

    /**
     * After a matched mix the incoming track, now the current one, is still off the user's own speed (up to 5% with the B2
     * split); this moves its speed back to 1.0 over [durationMs] (8 bars, 10-20 s, see [RateEase.backMs]) on a cosine curve,
     * every 100 ms. Pitch stays locked, so there is no click, only a tempo that settles too slowly to hear.
     */
    private fun easeRateBack(
        from: Float,
        durationMs: Long,
    ) {
        rateEaseJob?.cancel()
        rateEaseJob = null
        easingRate = 1f
        if (from == 1f) return
        val instanceId = player.currentPlaybackInstanceId
        easingRate = from
        rateEaseJob =
            scope.launch {
                var elapsed = 0L
                while (isActive && elapsed < durationMs) {
                    delay(PhaseLock.EASE_INTERVAL_MS.milliseconds)
                    elapsed += PhaseLock.EASE_INTERVAL_MS
                    // Another playback took over (a skip, a stop): its own rate was already reset with its player.
                    if (player.currentPlaybackInstanceId != instanceId) {
                        easingRate = 1f
                        return@launch
                    }
                    val rate = RateEase.rateAt(from, 1f, elapsed, durationMs)
                    easingRate = rate
                    player.setPrimaryPlaybackRate(rate)
                }
                easingRate = 1f
                if (player.currentPlaybackInstanceId == instanceId) player.setPrimaryPlaybackRate(1f)
            }
    }

    /** A matched mix that did not run: both players get their own speed back. */
    private fun abandonMatch() {
        player.setNextPlaybackRate(1f)
        player.setPrimaryPlaybackRate(1f)
        outgoingMoved = false
    }

    fun cancelAndroidCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeFramesActive = false
        crossfadeSkip = null
        crossfadeController.cancel()
        crossfadeCompletionGuard.clear()
        player.cancelNext()
        isCrossfading = false
        if (rateEaseJob != null || outgoingMoved) {
            rateEaseJob?.cancel()
            rateEaseJob = null
            easingRate = 1f
            outgoingMoved = false
            player.setPrimaryPlaybackRate(1f)
        }
    }

    fun cancelSongCache() {
        queuePreCacheScheduler.cancel()
    }

    // A song still fading out stays deferred until its tail's playback time has been counted.
    private fun activeSabrCacheIds(): Set<String> =
        activeSabrCacheTargets(
            current = player.currentPlaybackResource.value,
            currentSongId = player.currentSong.value?.id,
            playbackState = player.playbackStateFlow.value,
            preloaded = nextTrackPreloadResource,
            preloadedSongId = nextTrackPreloadToken?.queueSongId,
        ) + listOfNotNull(player.fadingOutSongId.value)

    fun scheduleQueuePreCache(sessionId: Long) {
        if (cacheQueueSessionId != sessionId) {
            cacheQueueSessionId = sessionId
            deferredSabrCacheSongs.clear()
            cacheRetryPolicy.reset()
        }
        if (Settings.shared.maxSongCacheSize == 0) {
            deferredSabrCacheSongs.clear()
            cancelSongCache()
            return
        }
        val currentResource = player.currentPlaybackResource.value
        val currentSong = player.currentSong.value
        pendingAutomaticCacheSongs.clear()
        automaticCacheTracks(currentSong, currentResource, player.isPlaying.value)
            .forEach { pendingAutomaticCacheSongs[it.id] = it }
        val targets = (deferredSabrCacheSongs.values + pendingAutomaticCacheSongs.values).distinctBy { it.id }
        if (targets.isEmpty()) return
        queuePreCacheScheduler.schedule {
            cacheQueueSequentially(
                targets = targets.filter { cacheRetryPolicy.canAttempt(it.id) },
                isCurrent = { sessionId == queue.queueSessionId },
                isCached = { id ->
                    audioCacheManager.isCached(id, readSpanProbe = true).also { cached ->
                        if (cached) {
                            audioCacheManager.sabrPlaybackCache.discard(id)
                            deferredSabrCacheSongs.remove(id)
                            pendingAutomaticCacheSongs.remove(id)
                            cacheRetryPolicy.succeeded(id)
                        }
                    }
                },
                cache = { song ->
                    if (!song.isLocal) {
                        cacheWhenSabrReleased(
                            song = song,
                            deferred = deferredSabrCacheSongs,
                            activeIds = ::activeSabrCacheIds,
                            resolve = {
                                val direct =
                                    player.currentPlaybackResource.value?.takeIf { it.videoId == song.id && !it.isSabr }
                                        ?: nextTrackPreloadResource?.takeIf { it.videoId == song.id && !it.isSabr }
                                val sabr = audioCacheManager.sabrPlaybackCache.candidate(song.id)
                                if (direct != null) {
                                    direct
                                } else if (sabr?.capture != null) {
                                    sabr.resource
                                } else if ((sabr != null || deferredSabrCacheSongs.containsKey(song.id)) &&
                                    sabr?.canDownload(Settings.shared.historyDuration) != true
                                ) {
                                    deferredSabrCacheSongs.remove(song.id)
                                    null
                                } else {
                                    fetchPlaybackResource(song, false, true).also { if (it == null) cacheRetryPolicy.failed(song.id) }
                                }
                            },
                            store = { resource ->
                                audioCacheManager.cacheSong(
                                    song = song,
                                    resource = resource,
                                    playbackInstanceId = player.currentPlaybackInstanceId,
                                    isCurrentSong = song.id == player.currentSong.value?.id,
                                )
                                audioCacheManager.isCached(resource.musicVideoId ?: song.id, readSpanProbe = true).also { cached ->
                                    if (cached) {
                                        pendingAutomaticCacheSongs.remove(song.id)
                                        cacheRetryPolicy.succeeded(song.id)
                                    } else if (resource.isSabr) {
                                        cacheRetryPolicy.failed(song.id)
                                    }
                                }
                            },
                        )
                    }
                },
                onFailure = { song, error ->
                    cacheRetryPolicy.failed(song.id)
                    Timber.tag(TAG).w(error, "Failed to cache song in queue: %s", song.id)
                },
            )
        }
    }

    fun consumeCrossfadeCompletion(completedPlaybackInstanceId: Long?): Boolean =
        crossfadeCompletionGuard.consume(completedPlaybackInstanceId)

    fun startPreloadedNextAtEof(completedPlaybackInstanceId: Long): Boolean {
        val token = nextTrackPreloadToken ?: return false
        if (!isPreloadedPlaybackModeCurrent()) {
            cancelNextTrackPreload()
            return false
        }
        if (nextTrackPreloadResource == null || nextTrackPreloadExpectedInstanceId != completedPlaybackInstanceId ||
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.id != token.queueSongId ||
            !player.isPreloadedPlaybackActive(token)
        ) {
            return false
        }
        // MetroLoop: Automix. A track that ends without a mix (a seek past the window) must not leave the next one parked at its cue.
        if (Settings.shared.metroLoopAutomix) player.releaseNextPlaybackHold()
        player.setNextVolume(100f)
        return player.startNextPlayback().also { if (!it) player.setNextVolume(0f) }
    }

    fun consumePreloadedNext(completedPlaybackInstanceId: Long): Boolean {
        val token = nextTrackPreloadToken ?: return false
        val resource = nextTrackPreloadResource ?: return false
        if (!isPreloadedPlaybackModeCurrent() || nextTrackPreloadExpectedInstanceId != completedPlaybackInstanceId ||
            AndroidDeviceConnect.manager.remote.isFollowing || AndroidListenTogetherManager.isGuestPlaybackLocked
        ) {
            cancelNextTrackPreload()
            return false
        }
        if (Settings.shared.metroLoopAutomix) player.releaseNextPlaybackHold() // MetroLoop: Automix, as in startPreloadedNextAtEof
        val swapped = player.swapToPreloadedQueueNext(token, resource, preloadedQueueSongForPromotion())
        endAutomix("the handover failed".takeUnless { swapped })
        // A render still running is for a change that has now happened.
        nextTrackPreloadJob?.cancel()
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadSong = null
        nextTrackPreloadSourceSong = null
        nextTrackPreloadExpectedInstanceId = 0L
        nextTrackPreloadAudioQuality = null
        nextTrackPreloadAttempt = null
        if (swapped) crossfadeController.cancel() else player.cancelNext()
        return swapped
    }

    private fun isPreloadedPlaybackModeCurrent(): Boolean {
        val sourceSong = nextTrackPreloadSourceSong ?: return false
        if (SoundProof.matches(sourceSong) || nextTrackPreloadSong?.let { SoundProof.matches(it) } == true) return false
        val attempt = nextTrackPreloadAttempt ?: return false
        return isQueuePlaybackModeCurrent(
            song = sourceSong,
            requestedWantVideo = attempt.wantVideo,
            currentVideoViewerVisible = Settings.shared.videoViewerVisible,
            videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
        )
    }

    private fun preloadedQueueSongForPromotion(): SongItem? {
        val sourceSong = nextTrackPreloadSourceSong ?: return nextTrackPreloadSong
        val selectedSong = nextTrackPreloadSong ?: return null
        val queueSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == nextTrackPreloadToken?.queueSongId }
                ?.let(SongMetadataState::apply) ?: return selectedSong
        return mergeSelectedQueueSong(selectedSong, sourceSong, queueSong)
    }

    private fun isCurrentPreloadTarget(
        sessionId: Long,
        trigger: NextTrackPreloadTrigger,
        currentVideoId: String,
        nextSong: SongItem,
        wantVideo: Boolean,
    ): Boolean =
        !AndroidDeviceConnect.manager.remote.isFollowing &&
            !AndroidListenTogetherManager.isGuestPlaybackLocked &&
            sessionId == queue.queueSessionId &&
            trigger.invalidationGeneration == nextTrackPreloadInvalidation.value &&
            player.currentPlaybackInstanceId == trigger.currentPlaybackInstanceId &&
            player.currentPlaybackResource.value?.videoId == currentVideoId &&
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.id == nextSong.id &&
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
            ) == wantVideo

    private class ArmedAutomix(
        val token: AndroidPlaybackPlayer.PlaybackPreloadToken,
        val transition: AutomixTransition,
        val nextSong: SongItem,
        val originalDurationMs: Long,
    )

    internal data class NextTrackPreloadAttempt(
        val currentPlaybackInstanceId: Long,
        val nextVideoId: String,
        val wantVideo: Boolean,
    )
}

internal suspend fun cacheQueueSequentially(
    targets: List<SongItem>,
    isCurrent: () -> Boolean,
    isCached: suspend (String) -> Boolean,
    cache: suspend (SongItem) -> Unit,
    onFailure: (SongItem, Exception) -> Unit,
) {
    for (song in targets) {
        if (!isCurrent()) return
        try {
            if (!isCached(song.id)) cache(song)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure(song, error)
        }
    }
}
