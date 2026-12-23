package com.metrolist.shared.ui.wrapped

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.TimeSource

@Composable
fun rememberWrappedSoundtrack(
    controller: PlaybackController,
    chapterSongs: List<SongItem>,
    chapter: Int,
    cycleExcerpts: Boolean,
): WrappedSoundtrack {
    val scope = rememberCoroutineScope()
    val currentSongs by rememberUpdatedState(chapterSongs)
    val soundtrack = remember(controller) { WrappedSoundtrack(controller, { currentSongs }, scope) }
    LaunchedEffect(soundtrack, controller) {
        controller.wrappedSoundtrackAllowed.collect { soundtrack.setAllowed(it) }
    }
    LaunchedEffect(soundtrack, controller, soundtrack.enabled) {
        val updates = if (soundtrack.enabled) controller.state else controller.presentationState
        updates.collect { soundtrack.onPlaybackChanged(it) }
    }
    LaunchedEffect(soundtrack, controller) {
        controller.playbackCommands.collect { soundtrack.onPlaybackCommand() }
    }
    LaunchedEffect(soundtrack, controller) {
        controller.playbackVolume?.collect { soundtrack.updateVolume() }
    }
    LaunchedEffect(soundtrack, chapter, cycleExcerpts) { soundtrack.selectChapter(chapter, cycleExcerpts) }
    LaunchedEffect(soundtrack, chapterSongs) { soundtrack.syncChapterSongs() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { soundtrack.onLeave() } // MetroLoop: T136
    DisposableEffect(soundtrack) { onDispose { soundtrack.stop() } }
    return soundtrack
}

/** Plays one song per chapter: [songs] holds each chapter's song, in chapter order. */
class WrappedSoundtrack internal constructor(
    private val controller: PlaybackController,
    private val songs: () -> List<SongItem>,
    private val scope: CoroutineScope,
    // MetroLoop: T136 what the files and the sound come from; tests bring their own.
    private val openLibrary: (() -> Unit) -> WrappedAudioLibrary = ::createWrappedAudioLibrary,
    private val openPlayer: (() -> Unit, () -> Unit, () -> Unit, Float) -> WrappedAudioPlayer = ::createWrappedAudioPlayer,
) {
    var enabled by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    /** MetroLoop: T136 on, but held: the song keeps its place and the user's own playback stays paused. */
    var paused by mutableStateOf(false)
        private set

    /** MetroLoop: T136 the last start gave up. [failed] also stays set when only one page's song could not be fetched. */
    internal var gaveUp by mutableStateOf(false)
        private set

    /** MetroLoop: T136 what happens when the app is left; Ander's recap keeps its place while a picture is shared. */
    internal var onLeave: () -> Unit = { stop() }

    /**
     * MetroLoop: T136 Ander's recap would rather play a song that is there than wait in silence for the page's own: the opening
     * song goes on while a later page's song downloads, and another song opens when the page's own cannot be fetched.
     */
    internal var anySongFirst = false
    private var allowed by mutableStateOf(false)
    private var playback by mutableStateOf(controller.state.value)
    val available: Boolean
        get() =
            allowed && controller.playbackVolume != null && (if (enabled) sessionSongs else songs()).isNotEmpty() &&
                !playback.isLoading && !playback.isReconnecting &&
                !playback.isVideoResolving && !playback.sleepTimerState.isActive && !playback.sleepTimerState.stopAfterCurrentSong

    private var normalPlayback: PlaybackUiState? = null
    private var normalGeneration = 0L
    private var normalCommandGeneration: Long? = null
    private var pausedPositionMs: Long? = null
    private var job: Job? = null
    private var player: WrappedAudioPlayer? = null
    private var incoming: WrappedAudioPlayer? = null
    private var library: WrappedAudioLibrary? = null
    private var sessionDownloadScope: CoroutineScope? = null
    private var sessionSlots: Semaphore? = null
    private var prepared: List<Deferred<String>> = emptyList()
    private var transitionJob: Job? = null
    private var excerptJob: Job? = null
    private var chapter = 0
    private var cycleExcerpts = false
    private var activeIndex = -1
    private var selectionId = 0L
    private var voiceId = 0L
    private var activeVoice = 0L
    private var pendingVoice = 0L
    private var outgoingGain = 1f
    private var incomingGain = 0f
    var playingSong by mutableStateOf<SongItem?>(null)
        private set
    private var sessionSongs: List<SongItem> = emptyList()
    private var pendingSelection: Job? = null
    private var songIndex = 0
    private var sessionId = 0L

    internal fun setAllowed(value: Boolean) {
        allowed = value
        if (!value && enabled) stop(resume = false)
    }

    internal fun onPlaybackChanged(value: PlaybackUiState) {
        playback = value
        if (enabled && (!available || (pausedPositionMs != null && !ownsPausedPlayback()))) stop(resume = false)
    }

    internal fun onPlaybackCommand() {
        if (enabled && normalCommandGeneration?.let { it != controller.playbackCommandGeneration } == true) stop(resume = false)
    }

    internal fun updateVolume() {
        controller.playbackVolume?.value?.let {
            player?.setVolume(it * outgoingGain)
            incoming?.setVolume(it * incomingGain)
        }
    }

    internal fun selectChapter(
        value: Int,
        cycleExcerpts: Boolean,
    ) {
        chapter = value
        this.cycleExcerpts = cycleExcerpts
        pendingSelection?.cancel()
        if (enabled && prepared.isNotEmpty() && !cycleExcerpts) {
            val index = songIndexFor(value) ?: return
            if (index == songIndex) return
            val pending = prepared[index]
            if (!isOpening() || (pending.isCompleted && !pending.isCancelled)) { // MetroLoop: T136
                selectionId++
                transitionJob?.cancel()
                transitionJob = null
                pendingVoice = 0L
                incoming?.close()
                incoming = null
                outgoingGain = 1f
                updateVolume()
                loading = player == null
                songIndex = activeIndex
                playingSong = sessionSongs.getOrNull(activeIndex)
            }
            if (pending.isCompleted) {
                if (!pending.isCancelled) changeSong(index) else onChapterDownloadFailed()
                return
            }
            // Keep the current song while the chapter's own song downloads, then switch if the chapter is still showing.
            val session = sessionId
            pendingSelection =
                scope.launch {
                    val ready =
                        try {
                            pending.await()
                            true
                        } catch (error: CancellationException) {
                            currentCoroutineContext().ensureActive()
                            false
                        } catch (_: Exception) {
                            false
                        }
                    if (enabled && session == sessionId && chapter == value) {
                        if (ready) changeSong(index) else onChapterDownloadFailed()
                    }
                }
        }
    }

    private fun onChapterDownloadFailed() {
        failed = true
        if (isOpening()) return // MetroLoop: T136
        if (player == null) fail() else loading = false
    }

    /** MetroLoop: T136 the first song is there and about to sound. */
    private fun isOpening() = anySongFirst && player == null && transitionJob?.isActive == true

    internal fun syncChapterSongs() {
        if (!enabled) return
        val knownIds = sessionSongs.map { it.id }.toSet()
        val additions =
            songs()
                .distinctBy { it.id }
                .filter { it.id !in knownIds }
                .take((12 - sessionSongs.size).coerceAtLeast(0))
        if (additions.isNotEmpty()) {
            sessionSongs = sessionSongs + additions
            if (prepared.isNotEmpty()) {
                val files = library
                val dlScope = sessionDownloadScope
                val slots = sessionSlots
                if (files != null && dlScope != null && slots != null) {
                    val session = sessionId
                    val extra =
                        additions.map { song ->
                            dlScope.async {
                                try {
                                    slots.withPermit { files.prepare(song) }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    if (session == sessionId) failed = true
                                    throw error
                                }
                            }
                        }
                    prepared = prepared + extra
                }
            }
        }
        if (!cycleExcerpts) selectChapter(chapter, false)
    }

    /** MetroLoop: T136 silence without ending the session, so the user's own playback does not start in the middle of the story. */
    internal fun pause() {
        if (!enabled || paused) return
        // While the opening song downloads nothing was paused yet, so there is nothing to hold.
        if (normalPlayback == null) return stop()
        paused = true
        player?.pause()
        incoming?.pause()
    }

    /** MetroLoop: T136 goes on where [pause] stopped. */
    internal fun resume() {
        if (!enabled || !paused) return
        paused = false
        player?.play()
        incoming?.play()
    }

    /** MetroLoop: T136 [mayStart] is asked again once the opening song is there; when it says no, nothing was touched. */
    fun toggle(mayStart: () -> Boolean = { true }) {
        if (enabled) {
            stop()
            return
        }
        if (!available || !mayStart()) return
        failed = false
        gaveUp = false // MetroLoop: T136
        val session = ++sessionId
        sessionSongs = songs().distinctBy { it.id }.take(12)
        sessionSlots = Semaphore(2)
        sessionDownloadScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        enabled = true
        loading = true
        songIndex = if (cycleExcerpts) 0 else songIndexFor(chapter) ?: 0
        // Commands on regular playback cancel the soundtrack from now on, including during the opening download.
        normalCommandGeneration = controller.playbackCommandGeneration
        job =
            scope.launch {
                try {
                    val files =
                        openLibrary {
                            scope.launch { if (session == sessionId) stop(resume = false) }
                        }
                    library = files
                    supervisorScope {
                        // Normal playback keeps going while the opening song downloads alone, so the switch is immediate.
                        var first = async { files.prepare(sessionSongs[songIndex]) }
                        first.join()
                        if (!enabled || session != sessionId) return@supervisorScope
                        var attempts = 1
                        // MetroLoop: T136 a few only, so that without a connection it gives up soon
                        val most = if (cycleExcerpts) sessionSongs.size else minOf(OPENING_TRIES, sessionSongs.size)
                        while (first.isCancelled && (cycleExcerpts || anySongFirst) && attempts < most) {
                            failed = true
                            songIndex = (songIndex + 1) % sessionSongs.size
                            first = async { files.prepare(sessionSongs[songIndex]) }
                            first.join()
                            if (!enabled || session != sessionId) return@supervisorScope
                            attempts++
                        }
                        if (first.isCancelled) {
                            fail()
                            return@supervisorScope
                        }
                        if (!mayStart()) {
                            stop(resume = false)
                            return@supervisorScope
                        }
                        normalPlayback = controller.state.value
                        normalGeneration = controller.playbackReplacementGeneration
                        if (normalPlayback?.isPlaying == true) {
                            controller.togglePlayPause()
                        }
                        normalCommandGeneration = controller.playbackCommandGeneration
                        if (normalPlayback?.isPlaying == true) {
                            check(withTimeoutOrNull(3_000) { controller.state.first { !it.isPlaying } } != null)
                        }
                        if (!enabled || session != sessionId) return@supervisorScope
                        pausedPositionMs = controller.currentPositionMs()
                        if (!ownsPausedPlayback()) {
                            stop(resume = false)
                            return@supervisorScope
                        }
                        files.activate()
                        val slots = sessionSlots ?: Semaphore(2).also { sessionSlots = it }
                        // MetroLoop: T136 the page that shows now and the ones after it first, then the ones before it
                        val from = if (anySongFirst) songIndexFor(chapter) ?: 0 else 0
                        prepared =
                            sessionSongs.indices
                                .sortedBy { (it - from).mod(sessionSongs.size) }
                                .associateWith { index ->
                                    if (index == songIndex) {
                                        first
                                    } else {
                                        async { slots.withPermit { files.prepare(sessionSongs[index]) } }
                                    }
                                }.let { files -> sessionSongs.indices.map(files::getValue) }
                        changeSong(songIndex)
                        // The reader may have moved on while the opening song downloaded.
                        if (!cycleExcerpts) selectChapter(chapter, false)
                        prepared.forEach { pending ->
                            try {
                                pending.await()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                if (session == sessionId) failed = true
                            }
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (session == sessionId) fail()
                }
            }
    }

    private fun changeSong(
        index: Int,
        restart: Boolean = false,
    ) {
        if (!enabled || prepared.isEmpty() || (!restart && index == activeIndex && transitionJob?.isActive != true)) return
        val session = sessionId
        val selection = ++selectionId
        songIndex = index
        pendingVoice = 0L
        incoming?.close()
        incoming = null
        transitionJob?.cancel()
        outgoingGain = 1f
        updateVolume()
        excerptJob?.cancel()
        transitionJob =
            scope.launch {
                var next: WrappedAudioPlayer? = null
                try {
                    loading = true
                    val path =
                        try {
                            prepared[index].await()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            if (enabled && session == sessionId && selection == selectionId) {
                                failed = true
                                if (cycleExcerpts) {
                                    playNext()
                                } else if (player == null) {
                                    fail()
                                } else {
                                    loading = false
                                }
                            }
                            return@launch
                        }
                    if (!enabled || session != sessionId || selection != selectionId) return@launch
                    val voice = ++voiceId
                    val voiceTransition = currentCoroutineContext()[Job]
                    pendingVoice = voice
                    val current =
                        openPlayer(
                            {
                                scope.launch {
                                    voiceTransition?.join()
                                    val currentTransition = transitionJob
                                    if (currentTransition !== voiceTransition) currentTransition?.join()
                                    if (session == sessionId && activeVoice == voice && songIndex == index &&
                                        incoming == null
                                    ) {
                                        if (cycleExcerpts) playNext() else changeSong(index, restart = true)
                                    }
                                }
                            },
                            {
                                scope.launch {
                                    if (session == sessionId &&
                                        (activeVoice == voice || pendingVoice == voice)
                                    ) {
                                        fail()
                                    }
                                }
                            },
                            {
                                scope.launch {
                                    if (session == sessionId &&
                                        (activeVoice == voice || pendingVoice == voice)
                                    ) {
                                        stop(resume = false)
                                    }
                                }
                            },
                            0f,
                        )
                    next = current
                    incoming = current
                    incomingGain = 0f
                    outgoingGain = 1f
                    updateVolume()
                    current.prepare(path)
                    if (!paused) current.play() // MetroLoop: T136
                    playingSong = sessionSongs[index]
                    loading = false
                    val previous = player
                    if (previous != null) {
                        val start = TimeSource.Monotonic.markNow()
                        do {
                            val progress = (start.elapsedNow().inWholeMilliseconds / 800f).coerceIn(0f, 1f)
                            outgoingGain = cos(progress * PI.toFloat() / 2f)
                            incomingGain = sin(progress * PI.toFloat() / 2f)
                            updateVolume()
                            if (progress == 1f) break
                            delay(20)
                        } while (true)
                        previous.close()
                    }
                    player = current
                    incoming = null
                    next = null
                    activeIndex = index
                    activeVoice = voice
                    pendingVoice = 0L
                    outgoingGain = 1f
                    incomingGain = 0f
                    updateVolume()
                    if (cycleExcerpts) {
                        excerptJob =
                            scope.launch {
                                delay(15_000)
                                if (session == sessionId) playNext()
                            }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (session == sessionId) fail()
                } finally {
                    next?.close()
                    if (session == sessionId && selection == selectionId) {
                        if (incoming === next) incoming = null
                        pendingVoice = 0L
                        outgoingGain = 1f
                        updateVolume()
                    }
                }
            }
    }

    // Read the report's current chapter songs, so chapters added by a later refresh map to their own song.
    private fun songIndexFor(chapter: Int): Int? {
        val id = songs().getOrNull(chapter)?.id ?: return null
        return sessionSongs.indexOfFirst { it.id == id }.takeIf { it >= 0 }
    }

    private fun playNext() {
        if (sessionSongs.isEmpty()) return
        // Skip songs whose download failed; one pass at most.
        val next =
            (1..sessionSongs.size)
                .map { (songIndex + it) % sessionSongs.size }
                .firstOrNull { index -> prepared.getOrNull(index)?.let { !(it.isCompleted && it.isCancelled) } ?: true }
                ?: return fail()
        changeSong(next, restart = true)
    }

    private fun fail() {
        if (!enabled) return
        failed = true
        gaveUp = true // MetroLoop: T136
        stop()
    }

    private fun ownsPausedPlayback(): Boolean {
        val saved = normalPlayback ?: return false
        val current = controller.state.value
        return controller.playbackReplacementGeneration == normalGeneration &&
            normalCommandGeneration == controller.playbackCommandGeneration && !current.isPlaying &&
            current.currentSong == saved.currentSong && current.queue == saved.queue &&
            current.currentQueueIndex == saved.currentQueueIndex &&
            pausedPositionMs?.let { abs(controller.currentPositionMs() - it) <= 1_000L } != false
    }

    internal fun stop(resume: Boolean = true) {
        if (!enabled) return
        val resumeNormalPlayback = resume && normalPlayback?.isPlaying == true && ownsPausedPlayback()
        sessionId++
        enabled = false
        loading = false
        paused = false // MetroLoop: T136
        job?.cancel()
        job = null
        transitionJob?.cancel()
        transitionJob = null
        excerptJob?.cancel()
        excerptJob = null
        prepared.forEach { it.cancel() }
        prepared = emptyList()
        sessionDownloadScope?.cancel()
        sessionDownloadScope = null
        sessionSlots = null
        incoming?.close()
        incoming = null
        runCatching { player?.close() }.onFailure { failed = true }
        player = null
        library?.close()
        library = null
        activeIndex = -1
        activeVoice = 0L
        pendingVoice = 0L
        playingSong = null
        sessionSongs = emptyList()
        pendingSelection?.cancel()
        pendingSelection = null
        normalPlayback = null
        normalCommandGeneration = null
        pausedPositionMs = null
        // The normal player stays loaded, preserving duplicate queue entries, radio state and shuffle order.
        if (resumeNormalPlayback) controller.togglePlayPause()
    }
}

/** MetroLoop: T136 how many songs may be tried before the music gives up. */
private const val OPENING_TRIES = 3

internal interface WrappedAudioPlayer {
    suspend fun prepare(path: String)

    fun play()

    fun pause() // MetroLoop: T136

    fun setVolume(volume: Float)

    fun close()
}

internal expect fun createWrappedAudioPlayer(
    onEnded: () -> Unit,
    onFailure: () -> Unit,
    onInterrupted: () -> Unit,
    volume: Float,
): WrappedAudioPlayer
