// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.playback.automix.BeatGrid
import com.metrolist.shared.playback.automix.MixCandidate
import com.metrolist.shared.playback.automix.MixCandidateType
import com.metrolist.shared.playback.automix.TrackAnalysis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** T139: where the next page's song starts, and how long it waits for a beat. */
class RecapBlendTest {
    /** Three minutes at 120 beats a minute: a beat at 250 ms and every 500 ms after it, a bar every 2 s from 250 ms. */
    private fun song(
        confidence: Float = 0.5f,
        bars: Float = 0.6f,
        candidates: List<MixCandidate> = emptyList(),
        introEndMs: Int? = null,
    ) = TrackAnalysis(
        trackId = "s",
        durationMs = 180_000,
        bpm = 120f,
        beatConfidence = confidence,
        beats = BeatGrid(250, 500f, List(355) { 0 }),
        downbeatConfidence = bars,
        audibleStartMs = 100,
        contentEndMs = 178_000,
        introEndMs = introEndMs,
        mixInCandidates = candidates,
    )

    @Test
    fun itStartsOnTheBarNearestTheStrongestEntry() {
        val entries =
            listOf(MixCandidate(8_400, 0.9f, MixCandidateType.PHRASE), MixCandidate(16_900, 0.7f, MixCandidateType.MAIN_DROP))
        assertEquals(16_250L, strongPoint(song(candidates = entries)))
        // Where the bars are a guess, any beat will do.
        assertEquals(16_750L, strongPoint(song(bars = 0.1f, candidates = entries)))
    }

    @Test
    fun itNeverSkipsMuchOfASong() {
        val late = listOf(MixCandidate(100_000, 1f, MixCandidateType.MAIN_DROP))
        assertEquals(12_250L, strongPoint(song(candidates = late, introEndMs = 12_100)))
        assertEquals(250L, strongPoint(song(candidates = late)))
    }

    @Test
    fun withoutClearBeatsItStartsAtTheBeginning() {
        assertNull(strongPoint(song(confidence = 0.1f)))
        assertNull(strongPoint(TrackAnalysis(trackId = "s", durationMs = 180_000)))
    }

    @Test
    fun itWaitsForTheNextBeatAndNoLonger() {
        val playing = song()
        assertEquals(190L, waitForBeat(playing, 10_000, 60))
        assertEquals(0L, waitForBeat(playing, 10_190, 60))
        // Too late for this beat, so it takes the one after it.
        assertEquals(499L, waitForBeat(playing, 10_191, 60))
        for (position in 0L..5_000L step 7) assertEquals(true, checkNotNull(waitForBeat(playing, position, 60)) in 0..500)
    }

    /** T145: a song that comes back goes on from the last beat before it stopped. */
    @Test
    fun aSongGoesOnFromTheBeatItStoppedAt() {
        assertEquals(20_750L, beatBefore(song(), 21_000))
        assertEquals(20_750L, beatBefore(song(), 20_750))
        assertNull(beatBefore(song(confidence = 0.1f), 21_000))
        assertNull(beatBefore(song(), 100))
        val hole = song().copy(beats = BeatGrid.fromTimes(intArrayOf(250, 750, 9_000, 9_500)))
        assertNull(beatBefore(hole, 8_000))
    }

    @Test
    fun aSongWithoutBeatsGoesOnWhereItStoppedAndNeverBeforeItsStart() {
        val blend = RecapBlend(analyzer = null)
        assertEquals(21_000L, blend.resumeMs("s", 21_000))
        assertEquals(0L, blend.resumeMs("s", -5))
    }

    @Test
    fun theStartDelayFollowsWhatIsMeasuredButNoHiccup() {
        assertEquals(80L, nextStartDelay(60, 700, 580))
        // Not moved yet, moved too far, and far too slow: none of it is this phone's delay.
        for (moved in listOf(0L, -40L, 720L, 200L)) assertEquals(60L, nextStartDelay(60, 700, moved))
        var delay = 60L
        repeat(20) { delay = nextStartDelay(delay, 700, 550) }
        assertTrue(delay in 145..150, "$delay")
    }

    @Test
    fun aSongWithoutABeatNearbyIsNotWaitedFor() {
        assertNull(waitForBeat(song(confidence = 0.1f), 10_000, 60))
        assertNull(waitForBeat(song(), 179_000, 60))
        val hole = song().copy(beats = BeatGrid.fromTimes(intArrayOf(250, 750, 9_000, 9_500)))
        assertNull(waitForBeat(hole, 1_000, 60))
        assertEquals(940L, waitForBeat(hole, 8_000, 60))
    }
}
