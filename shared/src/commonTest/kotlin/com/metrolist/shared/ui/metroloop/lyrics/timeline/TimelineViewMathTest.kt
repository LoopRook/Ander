// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): Timeline view maths.
package com.metrolist.shared.ui.metroloop.lyrics.timeline

import com.metrolist.shared.ui.metroloop.lyrics.core.LineTiming
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimelineViewMathTest {
    private fun estimatedLyric(
        index: Int,
        start: Long,
        end: Long,
        wordCount: Int = 4,
    ): TimelinePhrase {
        val base = lyric(index, start, end, wordCount)
        return base.copy(timing = LineTiming.ESTIMATED, words = base.words.map { it.copy(estimated = true) })
    }

    private fun worldOf(plan: TimelinePlan): TimelineWorld = TimelineWorldLayout.build(plan, widthsOf(plan), PhoneMetrics, 390.0)

    // ---- Phrase scale and alpha ---------------------------------------------------------------------------------------

    @Test
    fun thePhraseScaleIsTheOriginalsFocusTable() {
        assertEquals(1f, timelinePhraseScale(3, 3, 3, 0f, browsing = false))
        assertEquals(0.88f, timelinePhraseScale(4, 3, 3, 0f, browsing = false))
        assertEquals(0.88f, timelinePhraseScale(2, 3, 3, 0f, browsing = false))
        assertEquals(0.8f, timelinePhraseScale(5, 3, 3, 0f, browsing = false))
        assertEquals(0.8f, timelinePhraseScale(0, 3, 3, 0f, browsing = false))
    }

    @Test
    fun onAConnectorTheTwoPhrasesTradeScale() {
        assertEquals(0.94f, timelinePhraseScale(3, 3, 3, 0.5f, browsing = false), 1e-6f)
        assertEquals(0.94f, timelinePhraseScale(4, 3, 3, 0.5f, browsing = false), 1e-6f)
        assertEquals(0.88f, timelinePhraseScale(3, 3, 3, 1f, browsing = false), 1e-6f)
        assertEquals(1f, timelinePhraseScale(4, 3, 3, 1f, browsing = false), 1e-6f)
    }

    @Test
    fun whileBrowsingOnlyThePhraseUnderTheCameraIsFullSize() {
        assertEquals(1f, timelinePhraseScale(6, 6, 3, 0.5f, browsing = true))
        assertEquals(0.94f, timelinePhraseScale(3, 6, 3, 0.5f, browsing = true))
        assertEquals(0.94f, timelinePhraseScale(20, 6, 3, 0f, browsing = true))
    }

    @Test
    fun thePhraseAlphaIsOneExceptForTheTwoPhrasesOfAConnector() {
        for (i in 0..6) assertEquals(1f, timelinePhraseAlpha(i, 3, 0f, onConnector = false, browsing = false))
        assertEquals(0.56f, timelinePhraseAlpha(3, 3, 1f, onConnector = true, browsing = false), 1e-6f)
        assertEquals(1f, timelinePhraseAlpha(4, 3, 1f, onConnector = true, browsing = false), 1e-6f)
        assertEquals(0.78f, timelinePhraseAlpha(3, 3, 0.5f, onConnector = true, browsing = false), 1e-6f)
        assertEquals(0.78f, timelinePhraseAlpha(4, 3, 0.5f, onConnector = true, browsing = false), 1e-6f)
        assertEquals(1f, timelinePhraseAlpha(5, 3, 0.5f, onConnector = true, browsing = false))
        assertEquals(1f, timelinePhraseAlpha(3, 3, 0.5f, onConnector = true, browsing = true))
    }

    // ---- Reveal --------------------------------------------------------------------------------------------------------

    @Test
    fun aValueApproachesItsTargetAndSnapsAtTheEnds() {
        val v = timelineApproach(0f, 1f, 18f, 0.016)
        assertEquals((1 - kotlin.math.exp(-18 * 0.016)).toFloat(), v, 1e-6f)
        assertEquals(1f, timelineApproach(0.999f, 1f, 18f, 0.016))
        assertEquals(0f, timelineApproach(0.001f, 0f, 4.8f, 0.016))
    }

    // ---- Stage geometry ------------------------------------------------------------------------------------------------

    @Test
    fun theAnchorIsTheOriginalsFormula() {
        assertEquals(300f, timelineAnchorYDp(600f, 0f, 0f))
        assertEquals(300f + 0.35f * (120f - 100f), timelineAnchorYDp(600f, 120f, 100f), 1e-4f)
    }

    // ---- Estimated (line-only) ring --------------------------------------------------------------------------------------

    @Test
    fun anEstimatedRingRunsLinearlyBetweenWordCentres() {
        val plan = planOf(estimatedLyric(0, 0, 4000), lyric(1, 4100, 6000))
        val world = worldOf(plan)
        val node = world.nodes[0]
        val interp = TimelineInterpolator(plan.phrases)
        // Halfway between the starts of words 0 and 1, the ring is halfway between their centres.
        val half = interp.sample(500L)
        assertEquals(0, half.activeWordIndex)
        val expected = (node.slots[0].centerX + node.slots[1].centerX) / 2.0
        assertEquals(expected, timelineEstimatedRingX(node, half), 1e-6)
        // Equal steps in time give equal steps in x inside one word (no easing, no dwell).
        val a = timelineEstimatedRingX(node, interp.sample(100L))
        val b = timelineEstimatedRingX(node, interp.sample(200L))
        val c = timelineEstimatedRingX(node, interp.sample(300L))
        assertEquals(b - a, c - b, 1e-6)
        assertTrue(b > a)
    }

    @Test
    fun theEstimatedRingWaitsOnTheFirstWordInTheLeadIn() {
        val plan = planOf(estimatedLyric(0, 2000, 4000))
        val world = worldOf(plan)
        assertEquals(world.nodes[0].slots[0].centerX, timelineEstimatedRingX(world.nodes[0], TimelinePlaybackSample.LeadIn), 1e-9)
    }

    // ---- Frame clock ---------------------------------------------------------------------------------------------------

    @Test
    fun theFrameClockMovesEvenlyBetweenStaleTimerUpdates() {
        val clock = TimelineFrameClock()
        var source = 10_000L
        var nanos = 1_000_000_000L
        clock.advance(nanos, source, playing = true, speed = 1f)
        var previous = clock.positionMs
        var maxError = 0.0
        for (frame in 1..600) {
            nanos += 16_666_667L
            val trueMs = 10_000.0 + frame * 16.666667
            // The source only updates every third frame (a timer that misses vsync), and it is stale by up to 30 ms.
            if (frame % 3 == 0) source = (trueMs - 10.0).toLong()
            val p = clock.advance(nanos, source, playing = true, speed = 1f)
            assertTrue(p >= previous, "never runs backwards while playing (frame $frame)")
            assertTrue(p - previous < 40.0, "no catch-up leaps (frame $frame)")
            if (frame > 60) maxError = maxOf(maxError, abs(p - trueMs))
            previous = p
        }
        assertTrue(maxError < 60.0, "stays near the source (max error $maxError ms)")
    }

    @Test
    fun theFrameClockTakesASeekAtOnce() {
        val clock = TimelineFrameClock()
        var nanos = 0L
        clock.advance(nanos, 5_000, playing = true, speed = 1f)
        nanos += 16_666_667L
        clock.advance(nanos, 5_016, playing = true, speed = 1f)
        nanos += 16_666_667L
        assertEquals(60_000.0, clock.advance(nanos, 60_000, playing = true, speed = 1f))
        nanos += 16_666_667L
        assertEquals(2_000.0, clock.advance(nanos, 2_000, playing = true, speed = 1f))
    }

    @Test
    fun pausedTheFrameClockIsTheSourceAndResumesWithoutAJump() {
        val clock = TimelineFrameClock()
        assertEquals(7_000.0, clock.advance(1_000_000_000L, 7_000, playing = false, speed = 1f))
        // A long pause, then play: the first playing frame is the source, not the source plus the paused time.
        assertEquals(7_000.0, clock.advance(9_000_000_000L, 7_000, playing = true, speed = 1f))
        val next = clock.advance(9_016_666_667L, 7_016, playing = true, speed = 1f)
        assertTrue(next in 7_000.0..7_030.0)
    }

    @Test
    fun theFrameClockFollowsThePlaybackSpeed() {
        val clock = TimelineFrameClock()
        var nanos = 0L
        var source = 0.0
        clock.advance(nanos, 0, playing = true, speed = 2f)
        repeat(300) {
            nanos += 16_666_667L
            source += 16.666667 * 2.0
            clock.advance(nanos, source.toLong(), playing = true, speed = 2f)
        }
        assertTrue(abs(clock.positionMs - source) < 20.0)
    }

    // ---- Hit testing ---------------------------------------------------------------------------------------------------

    @Test
    fun aTapFindsTheWordUnderIt() {
        val plan = planOf(lyric(0, 0, 3000, wordCount = 3), lyric(1, 3500, 6000, wordCount = 2))
        val world = worldOf(plan)
        val node = world.nodes[1]
        // As the original, the words hang below their track.
        val onText = node.y + PhoneMetrics.railOffsetDp + 10.0
        val hit = timelineHitTest(world, node.slots[1].centerX, onText, 0, 1, 30.0, PhoneMetrics.railOffsetDp.toDouble(), 12.0)
        assertEquals(1, timelineHitPhrase(hit))
        assertEquals(1, timelineHitWord(hit))
        // On the track itself (above the words) it is still that phrase and word.
        val onTrack = timelineHitTest(world, node.slots[0].centerX, node.y, 0, 1, 30.0, PhoneMetrics.railOffsetDp.toDouble(), 12.0)
        assertEquals(timelineHit(1, 0), onTrack)
    }

    @Test
    fun aTapBesideTheWordsGivesThePhraseOrNothing() {
        val plan = planOf(lyric(0, 0, 3000, wordCount = 1))
        val world = worldOf(plan)
        val node = world.nodes[0]
        val rail = PhoneMetrics.railOffsetDp.toDouble()
        // The phrase is at least 96 dp wide, so a 60 dp word leaves room at the exit side.
        val padding = timelineHitTest(world, node.maxX - 1.0, node.y + rail + 5.0, 0, 0, 30.0, rail, 12.0)
        assertEquals(timelineHit(0, -1), padding)
        assertEquals(TIMELINE_NO_HIT, timelineHitTest(world, node.maxX + 200.0, node.y, 0, 0, 30.0, rail, 12.0))
        assertEquals(TIMELINE_NO_HIT, timelineHitTest(world, node.midX, node.y + rail + 200.0, 0, 0, 30.0, rail, 12.0))
        assertEquals(TIMELINE_NO_HIT, timelineHitTest(world, node.midX, node.y - 60.0, 0, 0, 30.0, rail, 12.0))
        // Only the phrases asked for are searched.
        assertEquals(TIMELINE_NO_HIT, timelineHitTest(world, node.midX, node.y, 1, 3, 30.0, rail, 12.0))
    }

    @Test
    fun anInstrumentalIsHitAsAWhole() {
        val plan = planOf(lyric(0, 0, 2000), instrumental(1, 2000, 8000), lyric(2, 8000, 10_000))
        val world = worldOf(plan)
        val node = world.nodes[1]
        val hit = timelineHitTest(world, node.slots[1].centerX, node.y, 0, 2, 30.0, PhoneMetrics.railOffsetDp.toDouble(), 12.0)
        assertEquals(timelineHit(1, -1), hit)
        assertEquals(2000L, timelineSeekTargetMs(plan.phrases[1], timelineHitWord(hit)))
    }

    @Test
    fun hitsPackAndUnpack() {
        for ((p, w) in listOf(0 to -1, 0 to 0, 12 to 3, 20_000 to 41, Int.MAX_VALUE to -1)) {
            val hit = timelineHit(p, w)
            assertEquals(p, timelineHitPhrase(hit))
            assertEquals(w, timelineHitWord(hit))
            assertTrue(hit != TIMELINE_NO_HIT)
        }
    }

    // ---- Seek and share ------------------------------------------------------------------------------------------------

    @Test
    fun aTapSeeksToATimedWordButToThePhraseStartOtherwise() {
        val timed = lyric(0, 1000, 4000, wordCount = 3)
        assertEquals(timed.words[2].startMs, timelineSeekTargetMs(timed, 2))
        assertEquals(1000L, timelineSeekTargetMs(timed, -1))
        assertEquals(1000L, timelineSeekTargetMs(timed, 9))
        val estimated = estimatedLyric(1, 5000, 9000)
        assertEquals(5000L, timelineSeekTargetMs(estimated, 2))
    }

    @Test
    fun aLongPressSharesTheWholeSourceLine() {
        val piece = lyric(0, 0, 1000).copy(text = "second half")
        assertEquals("the first half the second half", timelineShareText(piece, "  the first half the second half "))
        assertEquals("second half", timelineShareText(piece, null))
        assertEquals("second half", timelineShareText(piece, "   "))
        assertNull(timelineShareText(instrumental(1, 0, 5000), "anything"))
        assertNull(timelineShareText(piece.copy(text = " "), null))
    }

    // ---- Browse --------------------------------------------------------------------------------------------------------

    @Test
    fun movingTheFingerAgainstTheReadingDirectionOrDownBrowsesForward() {
        val plan = planOf(lyric(0, 0, 2000), lyric(1, 2500, 4000, rtl = true))
        val world = worldOf(plan)
        val ltr = world.nodes[0]
        val rtl = world.nodes[1]
        assertTrue(timelineBrowseForwardDp(-50.0, 0.0, ltr, PhoneMetrics) > 0.0)
        assertTrue(timelineBrowseForwardDp(50.0, 0.0, ltr, PhoneMetrics) < 0.0)
        assertTrue(timelineBrowseForwardDp(50.0, 0.0, rtl, PhoneMetrics) > 0.0)
        assertTrue(timelineBrowseForwardDp(0.0, 40.0, ltr, PhoneMetrics) > 0.0)
        assertTrue(timelineBrowseForwardDp(0.0, -40.0, rtl, PhoneMetrics) < 0.0)
        // A vertical drag of one step moves about one phrase (its width plus a connector), within the clamp.
        val oneStep = timelineBrowseForwardDp(0.0, PhoneMetrics.stepDropDp.toDouble(), ltr, PhoneMetrics)
        assertTrue(oneStep in PhoneMetrics.stepDropDp * 1.5..PhoneMetrics.stepDropDp * 6.0 + 1e-6)
    }

    @Test
    fun browsingStaysNearTheRibbon() {
        val plan = planOf(lyric(0, 0, 2000), lyric(1, 2500, 4000), lyric(2, 4500, 6000))
        val world = worldOf(plan)
        val lo = world.nodes.minOf { it.minX }
        val hi = world.nodes.maxOf { it.maxX }
        val overrun = 390.0 * TimelineViewSpec.BROWSE_OVERRUN_SHARE
        assertEquals(hi + overrun, timelineBrowseX(world, 0.0, 1e9, 1, 390.0), 1e-6)
        assertEquals(lo - overrun, timelineBrowseX(world, 0.0, -1e9, 1, 390.0), 1e-6)
        assertEquals(50.0, timelineBrowseX(world, 30.0, 20.0, 1, 390.0), 1e-9)
        assertEquals(10.0, timelineBrowseX(world, 30.0, 20.0, -1, 390.0), 1e-9)
    }

    @Test
    fun theNearestPhraseIsTheOneUnderTheCamera() {
        val plan = planOf(lyric(0, 0, 2000), lyric(1, 2500, 4000), lyric(2, 4500, 6000), lyric(3, 6500, 8000))
        val world = worldOf(plan)
        for (i in 0..3) assertEquals(i, timelineNearestPhrase(world, world.nodes[i].midX, hint = 0))
        // Far outside the hint window the search stays within three phrases of the hint.
        assertEquals(3, timelineNearestPhrase(world, 1e9, hint = 3))
        assertEquals(0, timelineNearestPhrase(world, -1e9, hint = 1))
    }

    // ---- The stage, frame by frame ---------------------------------------------------------------------------------------

    private fun songPlan(): TimelinePlan =
        planOf(
            lyric(0, 1000, 3000, wordCount = 4),
            lyric(1, 3200, 5000, wordCount = 3),
            instrumental(2, 5000, 11_000),
            estimatedLyric(3, 11_000, 14_000),
            lyric(4, 14_500, 17_000, wordCount = 5, rtl = true),
            lyric(5, 17_100, 19_000, wordCount = 2),
        )

    private fun boundStage(plan: TimelinePlan): TimelineStage {
        val stage = TimelineStage()
        stage.bind(plan, worldOf(plan), 390.0, 560.0, timelineAnchorYDp(560f, 0f, 0f).toDouble(), 0L)
        return stage
    }

    @Test
    fun playingThroughASongTheRingStaysOnStageAndTheCameraNeverJumps() {
        val plan = songPlan()
        val stage = boundStage(plan)
        var nanos = 1_000_000_000L
        var lastX = Double.NaN
        var lastY = Double.NaN
        var t = 0.0
        while (t < 20_000.0) {
            nanos += 16_666_667L
            t += 16.666667
            stage.step(nanos, t.toLong(), playing = true, speed = 1f)
            if (!lastX.isNaN()) {
                // A jump (a cut) moves hundreds of dp. The fastest connector here (RTL phrase 4 into phrase 5) moves the raw target
                // about 63 dp in one frame; the original's smoothed camera spreads that over the following frames.
                val move = hypot(stage.cameraX - lastX, stage.cameraY - lastY)
                assertTrue(move < 16.0, "camera moved $move dp in one frame at $t ms")
            }
            if (t > 300.0) assertTrue(stage.ringOnStage(), "ring off stage at $t ms")
            val active = stage.sample.activePhraseIndex
            assertTrue(active in stage.visibleFirst..stage.visibleLast, "active phrase culled at $t ms")
            lastX = stage.cameraX
            lastY = stage.cameraY
        }
    }

    @Test
    fun aBrowseFollowsTheFingerAndGlidesBack() {
        val plan = songPlan()
        val stage = boundStage(plan)
        var nanos = 1_000_000_000L
        val position = 2_000L
        // let the exponential camera settle on the ring first
        repeat(150) {
            nanos += 16_666_667L
            stage.step(nanos, position, playing = false, speed = 1f)
        }
        val before = stage.cameraX
        stage.beginBrowse()
        stage.browseBy(-120.0, 0.0)
        repeat(40) {
            nanos += 16_666_667L
            stage.step(nanos, position, playing = false, speed = 1f)
        }
        assertEquals(before + 120.0, stage.cameraX, 1.0)
        stage.endBrowse()
        var lastX = stage.cameraX
        repeat(60) {
            nanos += 16_666_667L
            stage.step(nanos, position, playing = false, speed = 1f)
            assertTrue(abs(stage.cameraX - lastX) < 30.0, "the return glides")
            lastX = stage.cameraX
        }
        assertEquals(before, stage.cameraX, 0.5)
    }

    @Test
    fun aPausedStageSettlesSoTheFrameLoopCanSleep() {
        val stage = boundStage(songPlan())
        var nanos = 1_000_000_000L
        var moving = true
        repeat(120) {
            nanos += 16_666_667L
            moving = stage.step(nanos, 4_000L, playing = false, speed = 1f)
        }
        assertFalse(moving)
    }

    @Test
    fun aFarSeekCutsTheCameraToTheRing() {
        val stage = boundStage(songPlan())
        var nanos = 1_000_000_000L
        var t = 1_000L
        repeat(30) {
            nanos += 16_666_667L
            t += 17
            stage.step(nanos, t, playing = true, speed = 1f)
        }
        nanos += 16_666_667L
        stage.step(nanos, 18_000L, playing = true, speed = 1f)
        assertTrue(stage.ringOnStage(), "after a seek across the song the ring is on the stage at once")
        assertEquals(5, stage.sample.activePhraseIndex)
        // the phrases around it are revealed at once too
        assertEquals(1f, stage.revealEased[5])
    }

    @Test
    fun reducedMotionSnapsTheCameraAndTheDotGlows() {
        val stage = boundStage(songPlan())
        stage.setMotion(false)
        var nanos = 1_000_000_000L
        stage.step(nanos, 2_000L, playing = true, speed = 1f)
        nanos += 16_666_667L
        stage.step(nanos, 18_000L, playing = true, speed = 1f)
        val target = stage.cameraX
        nanos += 16_666_667L
        stage.step(nanos, 18_017L, playing = true, speed = 1f)
        assertTrue(abs(stage.cameraX - target) < 10.0)
        for (v in stage.dotGlow) assertTrue(v == 0f || v == 1f)
        // The word glows still ease (T33): they set the sung word's room, and snapping them would make the line hop. The
        // placement test checks that the line slides smoothly under reduced motion.
    }

    @Test
    fun aShorterRebuiltPlanNeverLeavesTheStageIndexingPastIt() {
        // Review part 1, H1: an offset change can rebuild the plan with fewer phrases; the bind must re-cull at once.
        val long = songPlan()
        val stage = boundStage(long)
        var nanos = 1_000_000_000L
        repeat(10) {
            nanos += 16_666_667L
            stage.step(nanos, 18_000L, playing = false, speed = 1f)
        }
        val short = planOf(lyric(0, 1000, 3000), lyric(1, 3200, 5000))
        assertTrue(stage.bind(short, worldOf(short), 390.0, 560.0, timelineAnchorYDp(560f, 0f, 0f).toDouble(), 18_000L))
        assertTrue(stage.visibleLast <= 1 && stage.visibleFirst <= stage.visibleLast)
        assertEquals(2, stage.revealEased.size)
        assertTrue(stage.sample.activePhraseIndex <= 1)
        // binding the same thing again changes nothing, so it does not wake the frame loop
        assertFalse(stage.bind(short, stage.world!!, 390.0, 560.0, timelineAnchorYDp(560f, 0f, 0f).toDouble(), 18_000L))
    }

    @Test
    fun aLineOnlyPhraseNeverGlowsAWordAndItsDotsFillEvenly() {
        val plan = songPlan()
        val stage = boundStage(plan)
        var nanos = 1_000_000_000L
        var t = 11_000.0
        val offset = stage.wordOffset[3]
        var lastSung = 0f
        while (t < 13_900.0) {
            nanos += 16_666_667L
            t += 16.666667
            stage.step(nanos, t.toLong(), playing = true, speed = 1f)
            for (k in 0 until 4) {
                assertEquals(0f, stage.wordGlow[offset + k], "no word of a line-only phrase glows ($t ms)")
                assertEquals(0f, stage.dotGlow[offset + k], "no dot of a line-only phrase takes the glow ($t ms)")
            }
            val sung = (0 until 4).sumOf { stage.dotSung[offset + it].toDouble() }.toFloat()
            assertTrue(sung >= lastSung - 1e-4f, "the dots fill in order")
            lastSung = sung
        }
        assertTrue(stage.activeIsEstimated)
        assertTrue(lastSung > 2.5f, "the ring has passed most dots by the end of the line")
    }

    @Test
    fun aTimedPhraseGlowsItsCurrentWord() {
        val stage = boundStage(songPlan())
        var nanos = 1_000_000_000L
        var t = 1_000.0
        while (t < 1_400.0) {
            nanos += 16_666_667L
            t += 16.666667
            stage.step(nanos, t.toLong(), playing = true, speed = 1f)
        }
        assertTrue(stage.wordGlow[0] > 0.9f, "the first word glows (${stage.wordGlow[0]})")
        assertTrue(stage.dotGlow[0] > 0.9f)
        assertEquals(0f, stage.wordGlow[1])
    }

    @Test
    fun aTapOnTheStageMapsThroughTheCamera() {
        val plan = songPlan()
        val stage = boundStage(plan)
        var nanos = 1_000_000_000L
        repeat(5) {
            nanos += 16_666_667L
            stage.step(nanos, 1_200L, playing = false, speed = 1f)
        }
        val world = stage.world!!
        val node = world.nodes[0]
        val slot = node.slots[1]
        val x = stage.screenXDp(slot.centerX)
        val y = stage.screenYDp(node.y + PhoneMetrics.railOffsetDp + 8.0)
        assertEquals(timelineHit(0, 1), stage.hitTest(x, y, 30.0))
    }

    // ---- T100: edge fade, reveals, pulse and stepping ------------------------------------------------------------------

    @Test
    fun edgeFadeStopsAreStrictlyIncreasingForEveryHeightAndBarSize() {
        val bars = listOf(0f to 0f, 24f to 24f, 40f to 32f, 500f to 500f, 5000f to 9000f)
        for (heightDp in listOf(200f, 300f, 600f, 1000f, 2000f)) {
            for ((status, nav) in bars) {
                for (clearance in listOf(0f, 50f, heightDp * 0.45f)) {
                    val stops =
                        timelineEdgeFadeStops(
                            widthPx = 390f * 3f,
                            heightPx = heightDp * 3f,
                            density = 3f,
                            edgePaddingDp = 18f,
                            statusTopDp = status,
                            topClearanceDp = clearance,
                            bottomClearanceDp = clearance,
                            navBottomDp = nav,
                        )
                    assertEquals(5, stops.size)
                    val x = stops[0]
                    assertTrue(x.isFinite() && x > 0f && x < 0.5f, "horizontal fade $x")
                    for (i in 1..4) assertTrue(stops[i].isFinite() && stops[i] > 0f && stops[i] < 1f, "stop $i ${stops[i]}")
                    assertTrue(stops[1] < stops[2], "stops ${stops.toList()}")
                    assertTrue(stops[2] < stops[3], "stops ${stops.toList()}")
                    assertTrue(stops[3] < stops[4], "stops ${stops.toList()}")
                }
            }
        }
    }

    @Test
    fun edgeFadeStopsKeepTheFadeNearTheEdgesOnATallStage() {
        val stops = timelineEdgeFadeStops(1170f, 2532f, 3f, 18f, 24f, 0f, 0f, 24f)
        assertTrue(stops[1] < 0.2f && stops[2] < 0.25f, "top fade ${stops[1]}, ${stops[2]}")
        assertTrue(stops[3] > 0.8f && stops[4] > 0.85f, "bottom fade ${stops[3]}, ${stops[4]}")
    }

    @Test
    fun revealsGoFromHiddenToFullAndAreMonotonic() {
        for (count in 1..6) {
            for (k in 0 until count) {
                assertEquals(0f, timelineWordReveal(0f, k, count))
                assertEquals(1f, timelineWordReveal(1f, k, count))
                assertEquals(0f, timelineDotReveal(0f, k, count))
                assertEquals(1f, timelineDotReveal(1f, k, count))
                var previousW = -1f
                var previousD = -1f
                for (step in 0..20) {
                    val r = step / 20f
                    val w = timelineWordReveal(r, k, count)
                    val d = timelineDotReveal(r, k, count)
                    assertTrue(w in 0f..1f && d in 0f..1f, "range at $r")
                    assertTrue(w >= previousW - 1e-6f, "word reveal went back at $r")
                    assertTrue(d >= previousD - 1e-6f, "dot reveal went back at $r")
                    previousW = w
                    previousD = d
                }
            }
            // Later words never start before earlier ones, and there is a stagger early in the reveal.
            if (count >= 2) {
                val early = 0.25f
                val first = timelineWordReveal(early, 0, count)
                val last = timelineWordReveal(early, count - 1, count)
                assertTrue(first >= last - 1e-6f, "word stagger first $first last $last")
            }
        }
        // Bad inputs are safe.
        assertEquals(0f, timelineWordReveal(Float.NaN, 0, 0))
        assertEquals(1f, timelineWordReveal(2f, 3, 3))
    }

    @Test
    fun connectorTrackAlphaAndCometAreInRangeAndContinuous() {
        assertEquals(0f, timelineConnectorReveal(0f))
        assertEquals(1f, timelineConnectorReveal(1f))
        assertEquals(0f, timelineTrackReveal(0f))
        assertEquals(1f, timelineTrackReveal(1f))
        assertEquals(0f, timelineRevealAlpha(0f))
        assertEquals(1f, timelineRevealAlpha(1f))
        assertEquals(0f, timelineCometStrength(0f))
        var prevC = -1f
        var prevT = -1f
        var prevA = -1f
        var prevComet = -1f
        var cometRose = false
        var cometFell = false
        for (step in 0..100) {
            val r = step / 100f
            val c = timelineConnectorReveal(r)
            val t = timelineTrackReveal(r)
            val a = timelineRevealAlpha(r)
            val comet = timelineCometStrength(r)
            for (v in listOf(c, t, a, comet)) assertTrue(v.isFinite() && v in 0f..1f, "range at $r")
            assertTrue(c >= prevC - 1e-6f && t >= prevT - 1e-6f && a >= prevA - 1e-6f, "monotonic at $r")
            if (comet > prevComet + 1e-4f) cometRose = true
            if (comet < prevComet - 1e-4f) cometFell = true
            prevC = c
            prevT = t
            prevA = a
            prevComet = comet
        }
        assertTrue(cometRose && cometFell, "comet should rise and fade")
        assertEquals(0f, timelineCometStrength(1f))
        assertEquals(0f, timelineCometStrength(TimelineViewSpec.CONNECTOR_REVEAL_SHARE), "comet must be gone as the connector completes")
        assertEquals(0f, timelineConnectorReveal(Float.NaN))
    }

    @Test
    fun pulseIsBoundedPeriodicAndDiffersPerDot() {
        for (t in listOf(0.0, 0.1, 0.37, 1.0, 5.5)) {
            for (k in 0..4) {
                val v = timelinePulse(t, k)
                assertTrue(v.isFinite() && v in 0f..1f, "pulse $v")
            }
        }
        // Find the period without pinning the constant (compare several times so a half period does not count).
        var period = 0.0
        var candidate = 0.1
        while (candidate <= 6.0 && period == 0.0) {
            val matches =
                listOf(0.0, 0.13, 0.41).all { t ->
                    abs(timelinePulse(t + candidate, 0) - timelinePulse(t, 0)) < 1e-3f
                }
            if (matches) period = candidate
            candidate += 0.01
        }
        assertTrue(period > 0.0, "pulse is periodic")
        for (t in listOf(0.0, 0.1, 0.37, 1.0, 5.5)) {
            for (k in 0..4) {
                assertEquals(timelinePulse(t, k), timelinePulse(t + period, k), 1e-3f)
            }
        }
        assertTrue(abs(timelinePulse(0.2, 0) - timelinePulse(0.2, 1)) > 1e-3f)
        assertEquals(0f, timelinePulse(Double.NaN, 0))
        assertTrue(timelinePulse(Double.POSITIVE_INFINITY, 0).isFinite())
    }

    @Test
    fun instrumentalPulseIsStillWhenPausedOrMotionIsReduced() {
        assertEquals(0f, timelineInstrumentalPulse(0.2, 0, motion = false, playing = true))
        assertEquals(0f, timelineInstrumentalPulse(0.2, 0, motion = true, playing = false))
        assertTrue(timelineInstrumentalPulse(0.2, 0, motion = true, playing = true) > 0f)
    }

    @Test
    fun lineOnlyMarkerIsHiddenBeforeTheFirstPhraseAndShownOnConnectors() {
        assertFalse(timelineLineOnlyMarkerVisible(activeIsEstimated = true, leadIn = true))
        assertTrue(timelineLineOnlyMarkerVisible(activeIsEstimated = true, leadIn = false))
        assertFalse(timelineLineOnlyMarkerVisible(activeIsEstimated = false, leadIn = false))
    }

    @Test
    fun edgeFadesShrinkSmoothlyAtSplitScreenHeightsAndKeepAReadableBand() {
        var previous: FloatArray? = null
        var maxJump = 0f
        for (height in 300..400) {
            val h = height.toFloat()
            val stops = timelineEdgeFadeStops(390f * 3f, h * 3f, 3f, 18f, 24f, 112f, 108f, 24f)
            assertTrue(stops[1] < stops[2] && stops[2] < stops[3] && stops[3] < stops[4], "stops ${stops.toList()} at $h")
            assertTrue(stops[2] - stops[1] >= 0.15f, "readable band ${stops[2] - stops[1]} at $h")
            previous?.let { p -> for (i in 1..4) maxJump = maxOf(maxJump, abs(stops[i] - p[i])) }
            previous = stops
        }
        assertTrue(maxJump < 0.02f, "edge fade jumped $maxJump per dp near split screen")
    }

    @Test
    fun revealEasingHasExactEndsAndNoOvershoot() {
        assertEquals(0f, timelineRevealEased(-1f))
        assertEquals(0f, timelineRevealEased(0f))
        assertEquals(1f, timelineRevealEased(1f))
        assertEquals(1f, timelineRevealEased(4f))
        var prev = 0f
        for (step in 1..100) {
            val v = timelineRevealEased(step / 100f)
            assertTrue(v in 0f..1f, "range $v")
            assertTrue(v >= prev - 1e-6f, "monotonic")
            assertTrue(v - prev < 0.04f, "smooth")
            prev = v
        }
        assertEquals(0f, timelineRevealEased(Float.NaN))
    }

    @Test
    fun revealStepMovesToTargetIndependentOfFrameRate() {
        val seconds = 1.0
        val dt = 1.0 / 60.0
        var stepped = 0f
        repeat(60) { stepped = timelineRevealStep(stepped, 2, 1, browsing = false, dtSeconds = dt) }
        var coarse = 0f
        repeat(6) { coarse = timelineRevealStep(coarse, 2, 1, browsing = false, dtSeconds = dt * 10.0) }
        assertEquals(stepped, coarse, 1e-4f)
        // Active and earlier phrases reveal; the next phrase comes in more slowly; far ones stay hidden.
        var shown = 0f
        var upcoming = 0f
        var hidden = 0f
        repeat(120) {
            shown = timelineRevealStep(shown, 1, 2, browsing = false, dtSeconds = dt)
            upcoming = timelineRevealStep(upcoming, 3, 2, browsing = false, dtSeconds = dt)
            hidden = timelineRevealStep(hidden, 6, 2, browsing = false, dtSeconds = dt)
        }
        assertEquals(1f, shown)
        assertTrue(upcoming > 0f && upcoming <= 1f, "upcoming $upcoming")
        assertEquals(0f, hidden)
        // Browsing reveals everything.
        var browse = 0f
        repeat(240) { browse = timelineRevealStep(browse, 9, 2, browsing = true, dtSeconds = dt) }
        assertEquals(1f, browse)
        // Hidden phrases slide down when they are after the active one again.
        var leaving = 1f
        repeat(240) { leaving = timelineRevealStep(leaving, 6, 2, browsing = false, dtSeconds = dt) }
        assertEquals(0f, leaving)
        // Zero or negative time does nothing; large time clamps; bad input is safe.
        assertEquals(0.3f, timelineRevealStep(0.3f, 0, 0, browsing = false, dtSeconds = 0.0), 1e-6f)
        assertEquals(0.3f, timelineRevealStep(0.3f, 0, 0, browsing = false, dtSeconds = -1.0), 1e-6f)
        assertEquals(1f, timelineRevealStep(0.5f, 0, 0, browsing = false, dtSeconds = 100.0))
        assertEquals(0f, timelineRevealStep(0.5f, 9, 0, browsing = false, dtSeconds = 100.0))
        assertEquals(0f, timelineRevealStep(Float.NaN, 9, 0, browsing = false, dtSeconds = 1.0))
    }
}
