package com.metrolist.android.playback

import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ListeningCarry // MetroLoop: T87
import com.metrolist.shared.playback.ListeningHistoryClock
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AndroidListeningHistory(
    private val player: AndroidPlaybackPlayer,
    private val castState: StateFlow<CastState>,
    private val scope: CoroutineScope,
    private val recordPlay: suspend (SongItem, Long) -> Unit,
    private val nowMs: () -> Long = SystemClock::elapsedRealtime,
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private var pendingWrite: Job? = null
    private var listeningSongId: String? = null
    private var lastListeningSong: SongItem? = null
    private var listeningClock = ListeningHistoryClock(nowMs)

    // The outgoing song keeps its own session while it fades out under the promoted track.
    private var tailSong: SongItem? = null
    private var tailClock: ListeningHistoryClock? = null
    private var tailCarriedMs = 0L // MetroLoop: T87
    private var tailCarriedCounted = false // MetroLoop: T87
    private var listeningIsPlaying: Boolean = false
    private var continuedRequestId: Long? = null

    // MetroLoop: T87. A song that comes back after a Full song continues its earlier session and is not counted twice.
    private val carry = ListeningCarry()
    private var carriedMs = 0L
    private var carriedCounted = false

    /** MetroLoop: T87. [songId] is about to come back after a Full song. */
    fun carryOver(songId: String) = carry.carryOver(songId)

    /** MetroLoop: T99. A Full song is about to replace [songId]: its session is kept apart, also when the Full song is the same song. */
    fun setAside(songId: String) = carry.setAside(songId)

    private val reportingEnabledState = MutableStateFlow(true)
    val reportingEnabled = reportingEnabledState.asStateFlow()

    @Volatile
    var enabled = true
        private set

    // Device Connect toggles reporting off the main thread, so no toggle can land on a clock mid-handoff.
    @Synchronized
    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        reportingEnabledState.value = value
        if (!value) {
            tailSong = null
            tailClock = null
            tailCarriedMs = 0L // MetroLoop: T87
            tailCarriedCounted = false
            listeningSongId = null
            lastListeningSong = null
            listeningClock.reset()
            listeningIsPlaying = false
        } else {
            val song = player.currentSong.value
            listeningSongId = song?.id
            lastListeningSong = song
            listeningClock.reset()
            listeningIsPlaying = isPlaybackActive(player, castState)
            listeningClock.update(listeningIsPlaying, Settings.shared.pauseListenHistory)
        }
    }

    fun start() {
        scope.launch {
            snapshotFlow { Settings.shared.pauseListenHistory }.collect(::onHistoryPausedChanged)
        }
        scope.launch {
            observeAndroidScrobbles(
                player,
                castState,
                continuesPlayback = { it != null && it == continuedRequestId },
                onState = ::onPlaybackState,
            )
        }
        scope.launch {
            player.fadingOutSongId.collect(::onFadingOutSongChanged)
        }
    }

    // A route change that reissues the current song keeps its session, so one play is not recorded twice.
    fun continueSessionOnRequest(requestId: Long) {
        continuedRequestId = requestId
    }

    @Synchronized
    internal fun onPlaybackState(
        song: SongItem?,
        playing: Boolean,
        newPlayback: Boolean,
    ) {
        if (!enabled) return
        if (newPlayback || song?.id != listeningSongId) {
            val outgoing = lastListeningSong
            val tailPlayedMs = outgoing?.takeIf { tailSong == null }?.let { player.fadingOutPlayedSampler(it.id) }
            if (outgoing != null && tailPlayedMs != null) {
                tailSong = outgoing
                // The wall clock stops where the player reading starts, so no interval is counted twice.
                tailClock = listeningClock.also { it.followPlayed(tailPlayedMs) }
                // MetroLoop: T87. The fading song takes its carried session along.
                tailCarriedMs = carriedMs
                tailCarriedCounted = carriedCounted
                listeningClock = ListeningHistoryClock(nowMs)
                listeningIsPlaying = false
            } else {
                finishSession()
            }
            lastListeningSong = song
            listeningSongId = song?.id
            // MetroLoop: T87
            val back = song?.id?.let(carry::takeFor)
            carriedMs = back?.playedMs ?: 0L
            carriedCounted = back?.counted == true
        }
        listeningIsPlaying = playing
        listeningClock.update(playing, Settings.shared.pauseListenHistory)
    }

    @Synchronized
    internal fun onHistoryPausedChanged(paused: Boolean) {
        listeningClock.update(enabled && listeningIsPlaying, paused)
        tailClock?.setHistoryPaused(paused)
    }

    @Synchronized
    private fun onFadingOutSongChanged(songId: String?) {
        if (songId != tailSong?.id) finishTailSession()
    }

    private fun finishTailSession() {
        val song = tailSong ?: return
        val playTime = (tailClock?.elapsedMs() ?: 0L) + tailCarriedMs // MetroLoop: T87
        val alreadyCounted = tailCarriedCounted // MetroLoop: T87
        tailCarriedMs = 0L
        tailCarriedCounted = false
        tailSong = null
        tailClock = null
        recordIfQualified(song, playTime, alreadyCounted)
    }

    private fun finishSession() {
        val song = lastListeningSong
        val playTime = listeningClock.elapsedMs() + carriedMs // MetroLoop: T87
        val alreadyCounted = carriedCounted // MetroLoop: T87
        carriedMs = 0L
        carriedCounted = false
        lastListeningSong = null
        listeningSongId = null
        listeningClock.reset()
        listeningIsPlaying = false
        recordIfQualified(song, playTime, alreadyCounted)
    }

    private fun recordIfQualified(
        song: SongItem?,
        playTime: Long,
        alreadyCounted: Boolean = false, // MetroLoop: T87
    ) {
        val qualifies =
            song != null && enabled && !Settings.shared.pauseListenHistory && playTime >= Settings.shared.historyDuration * 1000L
        if (song != null) carry.finished(song.id, playTime, counted = alreadyCounted || qualifies) // MetroLoop: T87
        if (qualifies && !alreadyCounted && song != null) {
            val previousWrite = pendingWrite
            pendingWrite =
                writerScope.launch {
                    previousWrite?.join()
                    recordLocalPlayIfQualified(song, playTime)
                }
        }
    }

    @Synchronized
    fun flush(): Job? {
        finishTailSession()
        finishSession()
        val write = pendingWrite
        if (write == null) writerScope.cancel() else write.invokeOnCompletion { writerScope.cancel() }
        return write
    }

    private suspend fun recordLocalPlayIfQualified(
        song: SongItem,
        playTimeMs: Long,
    ) {
        Logger.i(REPORTING_TAG, "local-history attempt")
        try {
            withContext(Dispatchers.IO) {
                recordPlay(song, playTimeMs)
            }
            Logger.i(REPORTING_TAG, "local-history outcome=success")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(REPORTING_TAG, "local-history outcome=failure type=${error::class.simpleName}")
        }
    }
}
