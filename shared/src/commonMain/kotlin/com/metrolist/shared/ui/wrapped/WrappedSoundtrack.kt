package com.metrolist.shared.ui.wrapped

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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
    story: Any? = null, // MetroLoop: T145 another story of Ander's gets a soundtrack of its own, which knows no places yet
): WrappedSoundtrack {
    val scope = rememberCoroutineScope()
    val currentSongs by rememberUpdatedState(chapterSongs)
    val soundtrack = remember(controller, story) { WrappedSoundtrack(controller, { currentSongs }, scope) }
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
    private val clock: TimeSource = TimeSource.Monotonic, // MetroLoop: T148 what a blend is timed by; tests bring their own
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

    /** MetroLoop: T143 Ander's recap opens the song menu, so songs can be added to the user's own queue while the music is on. */
    internal var queueMayGrow = false

    /** MetroLoop: T139 how many different songs are fetched at most. */
    internal var songLimit = 12

    /** MetroLoop: T139 how one song gives way to the next in Ander's recap; null is Metrolist's own short crossfade. */
    internal var blend: SoundtrackBlend? = null

    /** MetroLoop: T145 a song that was heard before goes on where it stopped; Metrolist's Wrapped starts it again. */
    internal var keepsPlaces = false
    internal var places = mutableMapOf<String, Long>() // MetroLoop: T148 Ander's recap keeps them while it is open

    /** MetroLoop: T148 the last page's song plays to its end once, fades out and rests, instead of starting over. */
    internal var restsAtEnd = false

    /** MetroLoop: T148 the last song has ended; as after [pause], the user's own playback waits. */
    internal var rested by mutableStateOf(false)
        private set

    /** MetroLoop: T148 whether a song that rests may give way to a page's song by itself; not during a call. */
    internal var mayWake: () -> Boolean = { true }

    /** MetroLoop: T148 the page has not turned yet but will soon, by itself, so there is time to find a beat. */
    internal var turnsEarly = false

    /** MetroLoop: T148 how loud the last song still is as it fades out. */
    private var endGain = 1f
    private var endJob: Job? = null

    /** MetroLoop: T145 a song has a place once it was heard, until it ends. Desktop's player tells the end on a thread of its own. */
    private val heardVoices = mutableSetOf<Long>()
    private val endedVoices = MutableStateFlow(emptySet<Long>())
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

    /** MetroLoop: T143 a song went into the user's empty queue; from then on only their playing it ends the soundtrack. */
    private var queueStarts = false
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

    /** MetroLoop: T139 the next song is loaded but waits for its beat; only its change may start it. */
    private var incomingWaits = false

    /** MetroLoop: T139 how often the music was paused, and what a change that was paused waits for. */
    private var pauses = 0
    private var resumed = CompletableDeferred<Unit>()
    var playingSong by mutableStateOf<SongItem?>(null)
        private set
    private var sessionSongs: List<SongItem> = emptyList()
    private var pendingSelection: Job? = null
    private var songIndex by mutableIntStateOf(0) // MetroLoop: T148 the screen follows it

    /** MetroLoop: T148 the song that plays or is coming in. */
    internal val pageSong: SongItem? get() = if (enabled) sessionSongs.getOrNull(songIndex) else null
    private var sessionId = 0L

    internal fun setAllowed(value: Boolean) {
        allowed = value
        if (!value && enabled) stop(resume = false)
    }

    internal fun onPlaybackChanged(value: PlaybackUiState) {
        playback = value
        if (enabled && !undisturbed()) stop(resume = false)
    }

    internal fun onPlaybackCommand() {
        if (queueStarts) return // MetroLoop: T143
        if (enabled && normalCommandGeneration?.let { it != controller.playbackCommandGeneration } == true) stop(resume = false)
    }

    /**
     * MetroLoop: T143 runs [add], which puts a song into the user's own queue. Into an empty one their player loads it, with
     * commands of its own but without a sound; that is no reason to stop, and there is no paused place to give back.
     */
    internal fun addToQueue(add: () -> Unit) {
        if (enabled && normalPlayback != null && controller.state.value.currentSong == null) queueStarts = true
        add()
    }

    /** MetroLoop: T143 the user's own playback is still as the soundtrack left it. */
    internal fun undisturbed(): Boolean {
        val now = controller.state.value
        if (queueStarts) {
            return allowed && !now.isPlaying && !now.sleepTimerState.isActive && !now.sleepTimerState.stopAfterCurrentSong
        }
        return available && (pausedPositionMs == null || ownsPausedPlayback())
    }

    internal fun updateVolume() {
        controller.playbackVolume?.value?.let {
            player?.setVolume(it * outgoingGain * endGain)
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
        val wakes = rested && !isLastChapter() // MetroLoop: T148 the song rested by itself, so the page before it plays
        if (wakes) endRest()
        if (enabled && prepared.isNotEmpty() && !cycleExcerpts) {
            val index = songIndexFor(value) ?: return
            if (wakes && index == songIndex) return changeSong(index, restart = true)
            if (index == songIndex) return
            val pending = prepared[index]
            if (!isOpening() || (pending.isCompleted && !pending.isCancelled)) { // MetroLoop: T136
                selectionId++
                transitionJob?.cancel()
                transitionJob = null
                endTransition()
                if (blend == null || index == activeIndex || !pending.isCompleted || pending.isCancelled) outgoingGain = 1f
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

    /** MetroLoop: T139 a song's file, and word of it to [blend]. */
    private suspend fun WrappedAudioLibrary.fetch(song: SongItem): String {
        val path = prepare(song)
        val session = sessionDownloadScope
        if (session != null) blend?.songReady(session, song, path) { songs().drop(chapter).map { it.id } }
        return path
    }

    private fun onChapterDownloadFailed() {
        failed = true
        if (isOpening()) return // MetroLoop: T136
        if (player == null) fail() else loading = false
    }

    /**
     * MetroLoop: T139 leaves a change that is not finished. A blend lasts long enough to be interrupted often, so whichever song is
     * the louder one goes on from the level it has; Metrolist's short crossfade returns to the old song.
     */
    private fun endTransition() {
        val next = incoming
        if (blend != null && next != null && incomingGain > outgoingGain) {
            keepPlace(player, activeIndex, activeVoice) // MetroLoop: T145
            player?.close()
            player = next
            activeIndex = songIndex
            activeVoice = pendingVoice
            outgoingGain = incomingGain
        } else {
            keepPlace(next, songIndex, pendingVoice) // MetroLoop: T145
            next?.close()
            if (blend == null) outgoingGain = 1f
        }
        incoming = null
        incomingGain = 0f
        pendingVoice = 0L
    }

    /** MetroLoop: T145 remembers where the song at [index] stops, just before its [player] is closed. One that has ended starts again. */
    private fun keepPlace(
        player: WrappedAudioPlayer?,
        index: Int,
        voice: Long,
    ) {
        if (!keepsPlaces || player == null || voice !in heardVoices) return
        val song = sessionSongs.getOrNull(index)?.id ?: return
        if (voice in endedVoices.value) {
            places.remove(song)
        } else {
            // A player that is broken must not keep [stop] from giving the user's own playback back.
            runCatching { player.positionMs() }.getOrNull()?.takeIf { it > 0 }?.let { places[song] = it }
        }
    }

    // ---- MetroLoop: T148 the end of the story ----

    private fun isLastChapter() = restsAtEnd && !cycleExcerpts && chapter == songs().lastIndex

    /** The last song has played to its end. */
    private fun rest() {
        if (!paused) {
            paused = true
            pauses++
            resumed = CompletableDeferred()
        }
        rested = true
    }

    /** The page's song plays instead of the one that rests, or waits, paused, for the user while the music may not start. */
    private fun endRest() {
        if (mayWake()) wake() else rested = false
    }

    private fun wake() {
        rested = false
        paused = false
        resumed.complete(Unit)
    }

    /** The first page's song from its start, also after a pause or the end; no song keeps its place. */
    internal fun startOver() {
        if (!enabled) return
        chapter = 0
        pendingSelection?.cancel()
        // What plays now is left for good, as if it had ended.
        endedVoices.update { it + activeVoice + pendingVoice }
        places.clear()
        if (paused) endRest()
        changeSong(songIndexFor(0) ?: return, restart = true)
    }

    /** Null while the player does not know it yet, or is broken. */
    private fun timeLeft(): Long? =
        runCatching {
            val length = player?.durationMs()
            val position = player?.positionMs()
            if (length == null || position == null) null else length - position
        }.getOrNull()

    private suspend fun fadeAtEnd() {
        while (true) {
            val last = isLastChapter()
            if (!paused) {
                val left =
                    if (last &&
                        incoming == null
                    ) {
                        timeLeft()
                    } else {
                        null
                    }
                val gain = left?.let { (it.toFloat() / END_FADE_MS).coerceIn(0f, 1f) } ?: 1f
                if (gain != endGain) {
                    endGain = gain
                    updateVolume()
                }
            }
            delay(if (last) 50 else 500)
        }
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
                .take((songLimit - sessionSongs.size).coerceAtLeast(0))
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
                                    slots.withPermit { files.fetch(song) }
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
        pauses++
        resumed = CompletableDeferred()
        player?.pause()
        incoming?.pause()
    }

    /** MetroLoop: T136 goes on where [pause] stopped. */
    internal fun resume() {
        if (!enabled || !paused) return
        // MetroLoop: T148 after its end the last song starts over
        if (rested) {
            wake()
            return changeSong(songIndex, restart = true)
        }
        paused = false
        player?.play()
        if (!incomingWaits) incoming?.play()
        // MetroLoop: T145
        if (player != null) heardVoices += activeVoice
        if (incoming != null && !incomingWaits) heardVoices += pendingVoice
        resumed.complete(Unit)
    }

    private suspend fun whilePaused() {
        while (paused) resumed.await()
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
        sessionSongs = songs().distinctBy { it.id }.take(songLimit)
        sessionSlots = Semaphore(2)
        sessionDownloadScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        enabled = true
        loading = true
        songIndex = if (cycleExcerpts) 0 else songIndexFor(chapter) ?: 0
        // Commands on regular playback cancel the soundtrack from now on, including during the opening download.
        normalCommandGeneration = controller.playbackCommandGeneration
        if (restsAtEnd) endJob = scope.launch { fadeAtEnd() } // MetroLoop: T148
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
                        var first = async { files.fetch(sessionSongs[songIndex]) }
                        val tried = mutableMapOf(songIndex to first) // MetroLoop: T139
                        first.join()
                        if (!enabled || session != sessionId) return@supervisorScope
                        var attempts = 1
                        // MetroLoop: T136 a few only, so that without a connection it gives up soon
                        val most = if (cycleExcerpts) sessionSongs.size else minOf(OPENING_TRIES, sessionSongs.size)
                        while (first.isCancelled && (cycleExcerpts || anySongFirst) && attempts < most) {
                            failed = true
                            songIndex = (songIndex + 1) % sessionSongs.size
                            first = async { files.fetch(sessionSongs[songIndex]) }
                            tried[songIndex] = first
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
                                        // MetroLoop: T139 a song that failed just now is not fetched again
                                        tried[index]?.takeIf { anySongFirst }
                                            ?: async { slots.withPermit { files.fetch(sessionSongs[index]) } }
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
        transitionJob?.cancel()
        endTransition()
        songIndex = index
        // MetroLoop: T148 a song that is left while it fades out goes on from the level it has
        if (endGain < 1f) {
            outgoingGain *= endGain
            endGain = 1f
        }
        updateVolume()
        if (restart) places.remove(sessionSongs[index].id) // MetroLoop: T145 it has played to its end
        val outgoingFrom = outgoingGain // MetroLoop: T139 below 1 only when a blend was interrupted
        val turnedInSilence = paused // MetroLoop: T139
        val early = turnsEarly // MetroLoop: T148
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
                    blend?.lookUp(sessionSongs[index]) // MetroLoop: T148
                    val voice = ++voiceId
                    val voiceTransition = currentCoroutineContext()[Job]
                    pendingVoice = voice
                    val current =
                        openPlayer(
                            {
                                endedVoices.update { it + voice } // MetroLoop: T145 at once: the song may be left before the launch
                                scope.launch {
                                    voiceTransition?.join()
                                    val currentTransition = transitionJob
                                    if (currentTransition !== voiceTransition) currentTransition?.join()
                                    if (session == sessionId && activeVoice == voice && songIndex == index &&
                                        incoming == null
                                    ) {
                                        if (cycleExcerpts) {
                                            playNext()
                                        } else if (isLastChapter()) {
                                            rest() // MetroLoop: T148
                                        } else {
                                            changeSong(index, restart = true)
                                        }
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
                    incomingWaits = true // MetroLoop: T139
                    updateVolume()
                    current.prepare(path)
                    loading = false
                    val previous = player
                    // MetroLoop: T139
                    val onBeat = blend?.let { startInto(it, current, previous, sessionSongs[index].id, turnedInSilence, early) }
                    // MetroLoop: T148 without a beat the blend still starts in the middle of the time there was for one
                    if (early && onBeat == null && previous != null && !(turnedInSilence && paused)) delay(EARLY_BEAT_WAIT_MS / 2)
                    // MetroLoop: T139 a page turned while paused swaps the songs unheard; any other change waits for the music to go on.
                    val unheard = turnedInSilence && paused
                    if (previous != null && !unheard) whilePaused()
                    incomingWaits = false
                    if (unheard || previous == null) playingSong = sessionSongs[index]
                    if (!paused) { // MetroLoop: T136
                        current.play()
                        heardVoices += voice // MetroLoop: T145
                    }
                    if (unheard) {
                        keepPlace(previous, activeIndex, activeVoice) // MetroLoop: T145
                        previous?.close()
                    } else if (previous != null) {
                        var start = clock.markNow()
                        var before = 0L // MetroLoop: T139 how much of the blend was heard before a pause
                        var seenPauses = pauses
                        val length = (blend?.lengthMs ?: 800L).toFloat()
                        var measured = onBeat == null
                        do {
                            if (pauses != seenPauses) { // MetroLoop: T139
                                before += start.elapsedNow().inWholeMilliseconds
                                measured = true
                                whilePaused()
                                seenPauses = pauses
                                start = clock.markNow()
                            }
                            val elapsed = before + start.elapsedNow().inWholeMilliseconds
                            val progress = (elapsed / length).coerceIn(0f, 1f)
                            if (!measured && elapsed >= SETTLED_MS) {
                                measured = true
                                val moved = current.positionMs()?.minus(checkNotNull(onBeat))
                                if (moved != null) blend?.started(elapsed, moved)
                            }
                            outgoingGain = outgoingFrom * cos(progress * PI.toFloat() / 2f)
                            incomingGain = sin(progress * PI.toFloat() / 2f)
                            updateVolume()
                            if (incomingGain >= outgoingGain) playingSong = sessionSongs[index] // MetroLoop: T143 the louder song is named
                            if (progress == 1f) break
                            delay(20)
                        } while (true)
                        keepPlace(previous, activeIndex, activeVoice) // MetroLoop: T145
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
                    if (next !== player) next?.close() // MetroLoop: T139 endTransition may have kept it
                    if (session == sessionId && selection == selectionId) {
                        if (incoming === next) incoming = null
                        pendingVoice = 0L
                        outgoingGain = 1f
                        updateVolume()
                    }
                }
            }
    }

    /**
     * MetroLoop: T139 puts [next] at its strong point and holds it for the beat of the song that plays. The page has turned
     * already; only the sound waits. After a pause it looks for the next beat again. Returns where it starts when it was held for
     * a beat.
     */
    private suspend fun startInto(
        blend: SoundtrackBlend,
        next: WrappedAudioPlayer,
        playing: WrappedAudioPlayer?,
        songId: String,
        turnedInSilence: Boolean,
        early: Boolean,
    ): Long? {
        // MetroLoop: T145 a song that was heard before goes on at its place
        val from = places[songId]?.let { blend.resumeMs(songId, it) } ?: blend.startMs(songId) ?: return null
        if (!next.startAt(from)) return null
        val playingId = sessionSongs.getOrNull(activeIndex)?.id
        if (playing == null || playingId == null || (turnedInSilence && paused)) return null
        var seenPauses = if (paused) null else pauses
        while (true) {
            whilePaused()
            if (seenPauses != pauses) {
                seenPauses = pauses
                delay(SETTLED_MS) // The song that plays has to find its pace again, or its position tells the beat wrong.
                continue
            }
            val wait = playing.positionMs()?.let { blend.waitMs(playingId, it) } ?: return null
            if (wait > (if (early) EARLY_BEAT_WAIT_MS else BEAT_WAIT_MS)) return null // MetroLoop: T148
            delay(wait)
            if (seenPauses == pauses) return from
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
            (
                current.keepsPlaceOf(saved) ||
                    (
                        current.currentSong == saved.currentSong && current.queue == saved.queue &&
                            current.currentQueueIndex == saved.currentQueueIndex
                    )
            ) &&
            pausedPositionMs?.let { abs(controller.currentPositionMs() - it) <= 1_000L } != false
    }

    /**
     * MetroLoop: T143 the same song in the same entry of the queue. Its number may differ: adding a song that stood before it moves
     * that song to a later place.
     */
    private fun PlaybackUiState.keepsPlaceOf(saved: PlaybackUiState): Boolean {
        if (!queueMayGrow || currentSong?.id != saved.currentSong?.id) return false
        val entry = queueEntries?.getOrNull(currentQueueIndex)?.key
        val savedEntry = saved.queueEntries?.getOrNull(saved.currentQueueIndex)?.key
        return entry == null || savedEntry == null || entry == savedEntry
    }

    internal fun stop(resume: Boolean = true) {
        if (!enabled) return
        val resumeNormalPlayback = resume && normalPlayback?.isPlaying == true && ownsPausedPlayback()
        sessionId++
        enabled = false
        loading = false
        paused = false // MetroLoop: T136
        // MetroLoop: T148
        rested = false
        endJob?.cancel()
        endJob = null
        endGain = 1f
        job?.cancel()
        job = null
        transitionJob?.cancel()
        transitionJob = null
        excerptJob?.cancel()
        excerptJob = null
        prepared.forEach { it.cancel() }
        prepared = emptyList()
        blend?.ended() // MetroLoop: T139
        sessionDownloadScope?.cancel()
        sessionDownloadScope = null
        sessionSlots = null
        // MetroLoop: T145
        keepPlace(incoming, songIndex, pendingVoice)
        keepPlace(player, activeIndex, activeVoice)
        heardVoices.clear()
        endedVoices.value = emptySet()
        incomingWaits = false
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
        queueStarts = false // MetroLoop: T143
        // The normal player stays loaded, preserving duplicate queue entries, radio state and shuffle order.
        if (resumeNormalPlayback) controller.togglePlayPause()
    }
}

/** MetroLoop: T136 how many songs may be tried before the music gives up. */
private const val OPENING_TRIES = 3

/** MetroLoop: T148 how long the last song fades out before its end. */
private const val END_FADE_MS = 3_000L

/** MetroLoop: T148 how far off a beat may be that the next song waits for: after a tap or a swipe, and before a page turns by itself. */
internal const val BEAT_WAIT_MS = 400L
internal const val EARLY_BEAT_WAIT_MS = 600L

/** MetroLoop: T139 a new song has found its pace this long after its start. */
private const val SETTLED_MS = 700L

/** MetroLoop: T139 how one page's song gives way to the next (RecapBlend.kt). */
internal interface SoundtrackBlend {
    val lengthMs: Long

    /** [song]'s file is at [path] while [scope] is alive; [order] gives the songs from the page that shows now on. */
    fun songReady(
        scope: CoroutineScope,
        song: SongItem,
        path: String,
        order: () -> List<String>,
    )

    /** MetroLoop: T148 reads what the phone already knows of [song], quickly; asked right before the song starts. */
    suspend fun lookUp(song: SongItem) = Unit

    /** Where the song starts; null for its beginning, without waiting for a beat. */
    fun startMs(songId: String): Long?

    /** MetroLoop: T145 where a song goes on that stopped at [positionMs]. */
    fun resumeMs(
        songId: String,
        positionMs: Long,
    ): Long = positionMs

    /** How long to hold the next song while [playingId] is at [positionMs]; null for not at all. */
    fun waitMs(
        playingId: String,
        positionMs: Long,
    ): Long?

    /** [elapsedMs] after its start the song has moved [movedMs]; the difference is this device's start delay. */
    fun started(
        elapsedMs: Long,
        movedMs: Long,
    )

    /** The music is over and its files are about to go. */
    fun ended()
}

internal interface WrappedAudioPlayer {
    suspend fun prepare(path: String)

    fun play()

    fun pause() // MetroLoop: T136

    /** MetroLoop: T139 moves a prepared song to [positionMs]; false where that is not supported. */
    suspend fun startAt(positionMs: Long): Boolean = false

    /** MetroLoop: T139 null where it is not known. */
    fun positionMs(): Long? = null

    /** MetroLoop: T148 null where it is not known. */
    fun durationMs(): Long? = null

    fun setVolume(volume: Float)

    fun close()
}

internal expect fun createWrappedAudioPlayer(
    onEnded: () -> Unit,
    onFailure: () -> Unit,
    onInterrupted: () -> Unit,
    volume: Float,
): WrappedAudioPlayer
