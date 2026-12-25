/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T139: how the recap's music changes with the page: a blend of [BLEND_MS]. Where both songs have been analyzed (Android), the
 * new song also starts at a strong point, on a beat of the song before it. Neither song changes speed.
 */

package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.automix.MixCandidateType
import com.metrolist.shared.playback.automix.TrackAnalysis
import com.metrolist.shared.ui.wrapped.SoundtrackBlend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.roundToLong
import com.metrolist.shared.playback.automix.PlannerConstants as Limits

/** Finds the beats of a song in a file on the phone. */
interface RecapSongAnalyzer {
    /** An analysis the phone already has; quick. */
    suspend fun stored(song: SongItem): TrackAnalysis?

    /** Takes seconds. Null when the song cannot be analyzed. */
    suspend fun analyze(
        song: SongItem,
        path: String,
    ): TrackAnalysis?

    companion object {
        /** Set by the Android app; without one every change is the plain blend. */
        var installed: RecapSongAnalyzer? = null
    }
}

internal class RecapBlend(
    override val lengthMs: Long = BLEND_MS,
    private val analyzer: RecapSongAnalyzer? = RecapSongAnalyzer.installed,
) : SoundtrackBlend {
    private class Waiting(
        val song: SongItem,
        val path: String,
    )

    private val analyses = mutableMapOf<String, TrackAnalysis>()
    private val waiting = mutableListOf<Waiting>()
    private var worker: Job? = null

    override fun songReady(
        scope: CoroutineScope,
        song: SongItem,
        path: String,
        order: () -> List<String>,
    ) {
        val analyzer = analyzer ?: return
        if (song.id in analyses) return
        scope.launch {
            quietly { analyzer.stored(song) }?.let {
                analyses[song.id] = it
                return@launch
            }
            waiting += Waiting(song, path)
            if (worker?.isActive == true) return@launch
            // One at a time, the page that comes next first. The files are gone when the music ends, and so is this scope.
            worker =
                scope.launch {
                    while (waiting.isNotEmpty()) {
                        val pages = order()
                        val next = waiting.minBy { entry -> pages.indexOf(entry.song.id).let { if (it < 0) Int.MAX_VALUE else it } }
                        waiting -= next
                        quietly { analyzer.analyze(next.song, next.path) }?.let { analyses[next.song.id] = it }
                    }
                }
        }
    }

    /** The song may be there before [songReady]'s own look at what the phone has is done. */
    override suspend fun lookUp(song: SongItem) {
        if (analyzer == null || song.id in analyses) return
        withTimeoutOrNull(LOOK_UP_MS) { quietly { analyzer.stored(song) } }?.let { analyses[song.id] = it }
    }

    override fun ended() {
        worker?.cancel()
        worker = null
        waiting.clear()
    }

    override fun startMs(songId: String): Long? = analyses[songId]?.let(::strongPoint)

    /** T145: on the beat it stopped at, so that it still meets the beat of the song before it. */
    override fun resumeMs(
        songId: String,
        positionMs: Long,
    ): Long = analyses[songId]?.let { beatBefore(it, positionMs) } ?: positionMs.coerceAtLeast(0L)

    override fun waitMs(
        playingId: String,
        positionMs: Long,
    ): Long? = analyses[playingId]?.let { waitForBeat(it, positionMs, startDelay) }

    override fun started(
        elapsedMs: Long,
        movedMs: Long,
    ) {
        startDelay = nextStartDelay(startDelay, elapsedMs, movedMs)
    }

    private suspend fun quietly(read: suspend () -> TrackAnalysis?): TrackAnalysis? =
        try {
            read()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }

    private companion object {
        /** How long this phone takes from "play" to sound; measured at each start and kept for the next. */
        @Volatile
        var startDelay = 60L
    }
}

/** The length of the blend; the only place that sets it. */
internal const val BLEND_MS = 2_500L
private const val LOOK_UP_MS = 300L
private const val MAX_START_DELAY_MS = 400L

/** [now] moved a third of the way to what was measured, so one hiccup changes little; what cannot be true changes nothing. */
internal fun nextStartDelay(
    now: Long,
    elapsedMs: Long,
    movedMs: Long,
): Long {
    val measured = elapsedMs - movedMs
    return if (movedMs <= 0 || measured !in 0..MAX_START_DELAY_MS) now else (2 * now + measured) / 3
}

/** Beats further apart than this are a silent stretch: nobody waits for one. */
private const val MAX_WAIT_MS = 1_500L
private const val WEIGHT_MAIN_DROP = 0.5f
private const val WEIGHT_INTRO_DROP = 0.4f
private const val WEIGHT_PICKUP = 0.15f
private const val WEIGHT_PHRASE = 0.1f

private fun TrackAnalysis.beatsAreClear() = hasBeatGrid && beatConfidence >= Limits.MIN_BEAT_CONFIDENCE

private fun TrackAnalysis.barsAreClear() = beatsAreClear() && downbeatConfidence >= Limits.MIN_DOWNBEAT_CONFIDENCE

/**
 * Where a page's song starts: on the first beat of a bar at its strongest entry, such as the first chorus, and never more than a
 * quarter of the song or 45 seconds in. Null when its beats are unclear; it then starts at the beginning.
 */
internal fun strongPoint(song: TrackAnalysis): Long? {
    if (!song.hasStructure || !song.beatsAreClear()) return null
    val latest =
        song.audibleStartMs + minOf((song.durationMs * Limits.MAX_INCOMING_SKIP_FRACTION).roundToLong(), Limits.MAX_INCOMING_SKIP_MS)
    val entry =
        song.mixInCandidates
            .filter { it.timeMs in song.audibleStartMs..latest }
            .maxByOrNull { it.score + weight(it.type) }
            ?.timeMs
            ?: song.introEndMs?.takeIf { it in song.audibleStartMs..latest }
            ?: song.audibleStartMs
    val starts = (if (song.barsAreClear()) song.downbeatTimesMs() else song.beatTimesMs()).filter { it in song.audibleStartMs..latest }
    return starts.minByOrNull { abs(it - entry) }?.toLong()
}

private fun weight(type: MixCandidateType): Float =
    when (type) {
        MixCandidateType.MAIN_DROP -> WEIGHT_MAIN_DROP
        MixCandidateType.INTRO_DROP -> WEIGHT_INTRO_DROP
        MixCandidateType.PICKUP -> WEIGHT_PICKUP
        MixCandidateType.PHRASE -> WEIGHT_PHRASE
        else -> 0f
    }

/** The last beat of [song] until [positionMs]; null when its beats are unclear or none is close by. */
internal fun beatBefore(
    song: TrackAnalysis,
    positionMs: Long,
): Long? {
    if (!song.beatsAreClear()) return null
    return song
        .beatTimesMs()
        .lastOrNull { it <= positionMs }
        ?.toLong()
        ?.takeIf { positionMs - it <= MAX_WAIT_MS }
}

/** How long to hold the next song so it sounds on [playing]'s next beat; null when there is none close by. */
internal fun waitForBeat(
    playing: TrackAnalysis,
    positionMs: Long,
    startDelayMs: Long,
): Long? {
    if (!playing.beatsAreClear()) return null
    val soonest = positionMs + startDelayMs
    val beat = playing.beatTimesMs().firstOrNull { it >= soonest } ?: return null
    return (beat - soonest).takeIf { it <= MAX_WAIT_MS }
}
