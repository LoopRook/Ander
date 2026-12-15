// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): Timeline ring and camera maths.
package com.metrolist.shared.ui.metroloop.lyrics.timeline

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimelineCameraTest {
    private val m = PhoneMetrics
    private val viewport = 390.0

    private fun world(plan: TimelinePlan) = TimelineWorldLayout.build(plan, widthsOf(plan, 60f), m)

    private fun sample(
        phrase: Int,
        word: Int = 0,
        glide: Float = 0f,
        connector: Float = 0f,
    ) = TimelinePlaybackSample(phrase, word, 0f, glide, 0f, connector, false)

    private fun dist(
        a: WorldPoint,
        b: WorldPoint,
    ) = hypot(a.x - b.x, a.y - b.y)

    // --- ring ---

    // --- camera target ---

    @Test
    fun aNarrowPhraseIsCentredMoreThanItIsFollowed() {
        val w = world(planOf(lyric(0, 0, 1000, wordCount = 1), lyric(1, 1000, 2000, wordCount = 1)))
        val node = w.nodes[0]
        val ring = WorldPoint(node.midX + 30, node.y)
        val target = TimelineCamera.cameraTarget(w, sample(0), ring, viewport)
        val follow = (node.widthDp / (0.62 * viewport)).coerceIn(0.45, 0.88)
        val expected = node.midX + (ring.x + viewport * 0.04 - node.midX) * follow
        assertEquals(expected, target.x, 1e-9)
        assertEquals(ring.y, target.y)
    }

    @Test
    fun aWidePhraseFollowsTheRingAlmostCompletely() {
        val plan = TimelinePlan(listOf(lyric(0, 0, 9000, wordCount = 8)))
        val w = TimelineWorldLayout.build(plan, listOf(List(8) { 90f }), m)
        val node = w.nodes[0]
        val ring = WorldPoint(node.slots[6].centerX, node.y)
        val target = TimelineCamera.cameraTarget(w, sample(0, 6), ring, viewport)
        assertEquals(ring.x + viewport * 0.04, target.x, abs(ring.x - node.midX) * 0.13 + 1e-6)
    }

    @Test
    fun theCameraLeadsTheRingInTheDirectionTheLineReads() {
        val ltr = world(planOf(lyric(0, 0, 3000)))
        val rtl = world(TimelinePlan(listOf(lyric(0, 0, 3000, rtl = true))))
        val l = TimelineCamera.cameraTarget(ltr, sample(0, 1), ltr.nodes[0].wordCenter(1), viewport)
        val r = TimelineCamera.cameraTarget(rtl, sample(0, 1), rtl.nodes[0].wordCenter(1), viewport)
        assertTrue(l.x > ltr.nodes[0].midX, "leads rightwards when the line reads rightwards")
        assertEquals(-l.x, r.x, 1e-9)
    }

    @Test
    fun browsingFollowsTheFingerAlongTheRibbon() {
        val w = world(planOf(lyric(0, 0, 2000), lyric(1, 2000, 4000)))
        val t = TimelineCamera.browseTarget(w, w.nodes[1].entryX + 5)
        assertEquals(w.nodes[1].entryX + 5, t.x)
        assertEquals(w.nodes[1].y, t.y, 1e-9)
    }

    // --- no jumps while playing (the raw target; the follower is tested below) ---

    /** Realistic timing: every phrase's last word lasts at least 600 ms, gaps of several lengths, instrumentals, RTL lines. */
    private fun relaxedPlan() =
        planOf(
            lyric(0, 1000, 5000),
            lyric(1, 5000, 7400, wordCount = 2),
            lyric(2, 8000, 11_000),
            lyric(3, 12_500, 15_000, wordCount = 4),
            lyric(4, 17_500, 20_000, rtl = true),
            instrumental(5, 20_000, 28_000),
            lyric(6, 28_000, 31_000),
            lyric(7, 37_000, 40_000, rtl = true),
            instrumental(8, 40_000, 45_000),
        )

    /** Phrases of 120 to 400 ms that abut, one-word lines, and a last word of 90 ms. */
    private fun shortPlan() =
        planOf(
            lyric(0, 1000, 4000),
            lyric(1, 4000, 4300, wordCount = 1),
            lyric(2, 4300, 4420, wordCount = 1),
            lyric(3, 4420, 4600, wordCount = 2),
            lyric(4, 4600, 5200, wordCount = 3),
            lyric(5, 5200, 7000),
        )

    private class Scan(
        val maxRingSpeed: Double,
        val maxRingAt: Long,
        val maxCameraSpeed: Double,
        val maxCameraAt: Long,
    )

    private fun scan(plan: TimelinePlan): Scan {
        val w = world(plan)
        val interp = TimelineInterpolator(plan.phrases)
        var previousRing: WorldPoint? = null
        var previousCam: WorldPoint? = null
        var ring = 0.0
        var ringAt = 0L
        var cam = 0.0
        var camAt = 0L
        for (pos in 0L..plan.phrases.last().endMs + 2000) {
            val s = interp.sample(pos)
            val r = TimelineCamera.ringPose(w, s).point
            val c = TimelineCamera.cameraTarget(w, s, r, viewport)
            previousRing?.let {
                if (dist(it, r) > ring) {
                    ring = dist(it, r)
                    ringAt = pos
                }
            }
            previousCam?.let {
                if (dist(it, c) > cam) {
                    cam = dist(it, c)
                    camAt = pos
                }
            }
            previousRing = r
            previousCam = c
        }
        return Scan(ring, ringAt, cam, camAt)
    }

    @Test
    fun theRingAndTheCameraTargetMoveSmoothlyEveryMillisecondOfARealisticSong() {
        val r = scan(relaxedPlan())
        // As the original, the ring runs the S curve in 71% of the connector under an ease-in-out whose peak is about 2.4x its
        // mean speed, so on a tight connector (the last 28% of a 500 ms word) it peaks near 3.6 dp per ms. It is the marker,
        // not the camera; the camera is smoothed (tested below). A teleport would be tens of dp in 1 ms.
        assertTrue(r.maxRingSpeed < 5.0, "ring moved ${r.maxRingSpeed} dp in 1 ms at ${r.maxRingAt} ms")
        // The raw camera target follows that ring; what is drawn is the smoothed camera, held to 16 dp a frame below.
        assertTrue(r.maxCameraSpeed < 5.0, "camera target moved ${r.maxCameraSpeed} dp in 1 ms at ${r.maxCameraAt} ms")
        // and it actually travels: a bound that is never reached would prove nothing
        assertTrue(r.maxRingSpeed > 0.3)
    }

    @Test
    fun shortPhrasesCompressTheConnectorButStayContinuous() {
        // a last word of 90 ms keeps its dwell, so the connector is squeezed into 27 ms: fast (about 20 dp per ms) but never a teleport
        val r = scan(shortPlan())
        assertTrue(r.maxRingSpeed < 30.0, "ring moved ${r.maxRingSpeed} dp in 1 ms at ${r.maxRingAt} ms")
        assertTrue(r.maxCameraSpeed < 30.0, "camera target moved ${r.maxCameraSpeed} dp in 1 ms at ${r.maxCameraAt} ms")
        assertTrue(r.maxRingSpeed > 3.0, "the compression is real: this fixture is the fast case")
    }

    @Test
    fun aShortLastWordKeepsTheRingForMostOfItsTime() {
        // T100: the ring lingers on the last word for the first 65% of its length before travelling to the next phrase.
        val plan = shortPlan()
        val interp = TimelineInterpolator(plan.phrases)
        for (index in 1..4) {
            val p = plan.phrases[index]
            val word = p.words.last()
            val most = word.startMs + 0.6 * (word.endMs - word.startMs)
            var pos = word.startMs.toDouble()
            while (pos < most - 1) {
                val s = interp.sample(pos)
                assertTrue(s.activePhraseIndex == index && s.connectorFraction == 0f, "phrase $index left its last word early at $pos")
                pos += 1.0
            }
        }
    }

    @Test
    fun noRailOrConnectorFieldJumpsInsideAPhrase() {
        val plan = relaxedPlan()
        val interp = TimelineInterpolator(plan.phrases)
        var previous = interp.sample(0)
        for (pos in 1L..plan.phrases.last().endMs + 1000) {
            val s = interp.sample(pos)
            if (s.activePhraseIndex == previous.activePhraseIndex && !s.isLeadInBeforeStart) {
                assertTrue(abs(s.phraseRailFraction - previous.phraseRailFraction) < 0.02f, "rail jumped at $pos ms")
                assertTrue(abs(s.connectorFraction - previous.connectorFraction) < 0.02f, "connector jumped at $pos ms")
                assertTrue(s.phraseRailFraction >= previous.phraseRailFraction - 1e-6f, "rail went back at $pos ms")
            }
            previous = s
        }
    }

    @Test
    fun browsingMovesTheCameraOppositeToTheFinger() {
        assertEquals(400.0, TimelineCamera.browseCameraX(500.0, 100.0))
        assertEquals(600.0, TimelineCamera.browseCameraX(500.0, -100.0))
    }

    // --- cubic curve ---

    @Test
    fun theSubCurveEndsWhereTheCurveIsAtThatParameter() {
        val c = CubicCurve.sConnector(WorldPoint(0.0, 0.0), WorldPoint(100.0, -70.0))
        for (t in listOf(0.0, 0.2, 0.5, 0.9, 1.0)) {
            val sub = c.subCurve(t)
            assertTrue(dist(sub.p3, c.pointAt(t)) < 1e-12)
            assertTrue(dist(sub.pointAt(0.5), c.pointAt(t * 0.5)) < 1e-9, "same shape at t=$t")
        }
        assertTrue(dist(c.subCurve(1.0).pointAt(0.37), c.pointAt(0.37)) < 1e-9)
    }

    @Test
    fun theConnectorLeavesAndArrivesHorizontally() {
        val c = CubicCurve.sConnector(WorldPoint(10.0, 0.0), WorldPoint(110.0, -70.0))
        assertEquals(c.p0.y, c.p1.y)
        assertEquals(c.p3.y, c.p2.y)
        assertEquals(c.p1.x, c.p2.x)
        assertEquals(60.0, c.p1.x)
    }

    @Test
    fun arcLengthIsExactForAStraightLineAndInvertible() {
        val line = CubicCurve(WorldPoint(0.0, 0.0), WorldPoint(10.0, 0.0), WorldPoint(20.0, 0.0), WorldPoint(30.0, 0.0))
        assertEquals(30.0, line.length, 1e-9)
        assertEquals(0.5, line.parameterAtDistance(15.0), 1e-9)
        val s = CubicCurve.sConnector(WorldPoint(0.0, 0.0), WorldPoint(100.0, -70.0))
        var previous = -1.0
        for (k in 0..50) {
            val t = s.parameterAtDistance(s.length * k / 50)
            assertTrue(t >= previous)
            previous = t
        }
        assertEquals(0.0, s.parameterAtDistance(-5.0))
        assertEquals(1.0, s.parameterAtDistance(1e9))
        assertEquals(0.5, s.parameterAtDistance(s.length / 2), 0.02)
    }

    // --- the follower (the original's exponential camera) ---

    private val stepDrop = m.stepDropDp.toDouble()

    private fun follower(at: WorldPoint = WorldPoint(0.0, 0.0)): TimelineCameraFollower =
        TimelineCameraFollower().also { it.step(0.0, at, browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop) }

    @Test
    fun theFirstStepPlacesTheCameraOnItsTarget() {
        val f = TimelineCameraFollower()
        val p = f.step(5000.0, WorldPoint(120.0, -80.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(WorldPoint(120.0, -80.0), p)
        assertEquals(TimelineCameraStep.CUT, f.lastStep)
    }

    @Test
    fun whileTrackingTheCameraClosesTheGapExponentially() {
        val f = follower()
        val p = f.step(16.0, WorldPoint(40.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        val share = 1.0 - kotlin.math.exp(-TimelineCameraFollower.FOLLOW_RATE * 0.016)
        assertEquals(40.0 * share, p.x, 1e-9)
        assertEquals(TimelineCameraStep.TRACKING, f.lastStep)
        // and it gets there: after two seconds of frames the gap is 40 exp(-8.2 x 2) dp, well under a thousandth
        var q = p
        for (k in 2..125) q = f.step(16.0 * k, WorldPoint(40.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertTrue(abs(q.x - 40.0) < 1e-3, "still ${40.0 - q.x} dp away")
    }

    @Test
    fun browsingFollowsTheFingerAtTheFasterRate() {
        val f = follower()
        val p = f.step(16.0, WorldPoint(40.0, 0.0), browsing = true, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(40.0 * (1.0 - kotlin.math.exp(-TimelineCameraFollower.BROWSE_RATE * 0.016)), p.x, 1e-9)
    }

    @Test
    fun aFarTargetIsACut() {
        // more than 3.2 steps down
        val down = follower()
        down.step(16.0, WorldPoint(0.0, -3.3 * stepDrop), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.CUT, down.lastStep)
        val nearDown = follower()
        nearDown.step(16.0, WorldPoint(0.0, -3.1 * stepDrop), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.TRACKING, nearDown.lastStep)
        // more than 2.4 stage widths across
        val across = follower()
        across.step(16.0, WorldPoint(2.5 * viewport, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.CUT, across.lastStep)
        val nearAcross = follower()
        nearAcross.step(16.0, WorldPoint(2.3 * viewport, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.TRACKING, nearAcross.lastStep)
    }

    @Test
    fun aFarTargetWhileBrowsingIsFollowedNotCut() {
        val f = follower()
        f.step(16.0, WorldPoint(0.0, -10 * stepDrop), browsing = true, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.TRACKING, f.lastStep)
    }

    @Test
    fun aSongChangeCutsEvenWhenTheNewTargetIsClose() {
        val f = follower()
        f.cut()
        val p = f.step(16.0, WorldPoint(5.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(WorldPoint(5.0, 0.0), p)
        assertEquals(TimelineCameraStep.CUT, f.lastStep)
        // only once
        f.step(32.0, WorldPoint(10.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.TRACKING, f.lastStep)
    }

    @Test
    fun withReducedMotionTheCameraIsAlwaysOnItsTarget() {
        val f = follower()
        val p = f.step(16.0, WorldPoint(40.0, -20.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop, motion = false)
        assertEquals(WorldPoint(40.0, -20.0), p)
    }

    @Test
    fun theReturnAfterBrowsingStartsWhereTheCameraIsAndArrivesOnTime() {
        val f = follower(WorldPoint(300.0, 0.0))
        f.beginReturn(TimelineCameraFollower.RESUME_SYNC_RETURN_MS)
        val target = WorldPoint(0.0, 0.0)
        val start = f.step(1000.0, target, browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(300.0, start.x, 1e-9, "the first frame of the return is where the camera was")
        assertEquals(TimelineCameraStep.RETURNING, f.lastStep)
        val half =
            f.step(
                1000.0 + TimelineCameraFollower.RESUME_SYNC_RETURN_MS / 2,
                target,
                browsing = false,
                stageWidthDp = viewport,
                stepDropDp = stepDrop,
            )
        assertTrue(half.x in 1.0..299.0, "on the way at half time (${half.x})")
        val end =
            f.step(
                1000.0 + TimelineCameraFollower.RESUME_SYNC_RETURN_MS,
                target,
                browsing = false,
                stageWidthDp = viewport,
                stepDropDp = stepDrop,
            )
        assertEquals(0.0, end.x, 1e-9)
        assertFalse(f.isReturning)
    }

    @Test
    fun aReturnFromFarAwayIsStillAGlideNotACut() {
        val f = follower(WorldPoint(10 * viewport, -10 * stepDrop))
        f.beginReturn(TimelineCameraFollower.RETURN_AFTER_TAP_MS)
        f.step(16.0, WorldPoint(0.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraStep.RETURNING, f.lastStep)
    }

    @Test
    fun resetPlacesTheCameraOnTheTarget() {
        val f = follower()
        f.reset()
        val p = f.step(16.0, WorldPoint(33.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(WorldPoint(33.0, 0.0), p)
    }

    @Test
    fun theFrameTimeIsClampedAndTimeRunningBackwardsNeverCrashes() {
        val f = follower()
        f.step(10_000.0, WorldPoint(1.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraFollower.MAX_DT_SECONDS, f.lastDtSeconds)
        f.step(5_000.0, WorldPoint(2.0, 0.0), browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
        assertEquals(TimelineCameraFollower.MIN_DT_SECONDS, f.lastDtSeconds)
    }

    /** The camera at 60 fps over a song, fed the real camera target: the largest move between two frames. */
    private fun maxFrameMoves(plan: TimelinePlan): Pair<Double, Double> {
        val w = world(plan)
        val interp = TimelineInterpolator(plan.phrases)
        val f = TimelineCameraFollower()
        var previousCam: WorldPoint? = null
        var previousTarget: WorldPoint? = null
        var camMax = 0.0
        var targetMax = 0.0
        var t = 0.0
        while (t < plan.phrases.last().endMs + 1500) {
            val s = interp.sample(t.toLong())
            val target = TimelineCamera.cameraTarget(w, s, TimelineCamera.ringPose(w, s).point, viewport)
            val cam = f.step(t, target, browsing = false, stageWidthDp = viewport, stepDropDp = stepDrop)
            previousCam?.let { camMax = maxOf(camMax, dist(it, cam)) }
            previousTarget?.let { targetMax = maxOf(targetMax, dist(it, target)) }
            previousCam = cam
            previousTarget = target
            t += 1000.0 / 60.0
        }
        return camMax to targetMax
    }

    @Test
    fun theSmoothedCameraNeverWhipsOnTightConnectors() {
        // Short phrases squeeze a connector into a few frames, so the raw target leaps; the smoothed camera spreads the leap
        // over the following frames (review part 1, M1: 62.6 dp in one frame before the smoothing).
        // An exponential follower never moves faster than its target, and it spreads a leap: its largest move is well under
        // the target's largest one.
        val (cam, target) = maxFrameMoves(shortPlan())
        assertTrue(target > 30.0, "the fixture is the fast case (target moved $target dp in a frame)")
        assertTrue(cam <= target + 1e-9, "camera $cam dp outran its target $target dp")
        assertTrue(cam < 0.6 * target, "camera moved $cam dp in one frame for a target leap of $target dp")
        val (relaxedCam, relaxedTarget) = maxFrameMoves(relaxedPlan())
        assertTrue(relaxedCam < 16.0, "camera moved $relaxedCam dp in one frame on a relaxed song (target $relaxedTarget dp)")
    }

    // ---- T100: ring pose along the path ---------------------------------------------------------------------------------

    @Test
    fun theRingWaitsOnTheEntryWordAndFollowsWordCentres() {
        val plan = planOf(lyric(0, 1000, 4000, wordCount = 3), lyric(1, 5000, 7000, wordCount = 2))
        val w = world(plan)
        val interp = TimelineInterpolator(plan.phrases)
        val node = w.nodes[0]
        val lead = TimelineCamera.ringPose(w, interp.sample(0.0))
        assertEquals(WorldPoint(node.slots[0].centerX, node.y), lead.point)
        assertEquals(0.0, lead.curveT)
        val atWord = TimelineCamera.ringPose(w, interp.sample(1000.0))
        assertEquals(node.slots[0].centerX, atWord.point.x, 1e-9)
        val mid = TimelineCamera.ringPose(w, interp.sample(1500.0))
        assertEquals((node.slots[0].centerX + node.slots[1].centerX) / 2.0, mid.point.x, 0.2)
        assertEquals(node.y, mid.point.y)
    }

    @Test
    fun aLongGapRestsOnTheLastWordThenTravelsTheWholePath() {
        val plan = planOf(lyric(0, 0, 1000, wordCount = 1), lyric(1, 60_000, 62_000, wordCount = 1))
        val w = world(plan)
        val interp = TimelineInterpolator(plan.phrases)
        val node = w.nodes[0]
        val rest = TimelineCamera.ringPose(w, interp.sample(20_000.0))
        assertEquals(node.slots[0].centerX, rest.point.x, 1e-9)
        assertEquals(0.0, rest.curveT)
        // Near the next phrase the ring is on the connector, and curveT grows monotonically.
        var lastT = -1.0
        var sawCurve = false
        var lastX = rest.point.x
        var pos = 59_000.0
        while (pos < 60_000.0) {
            val pose = TimelineCamera.ringPose(w, interp.sample(pos))
            assertTrue(pose.curveT >= lastT - 1e-9, "curveT went back at $pos")
            assertTrue(pose.curveT in 0.0..1.0)
            if (pose.curveT > 0.0 && pose.curveT < 1.0) sawCurve = true
            lastT = pose.curveT
            lastX = pose.point.x
            pos += 10.0
        }
        assertTrue(sawCurve, "the ring crosses the connector curve")
        assertTrue(lastX > rest.point.x)
        // Arrives at the next phrase's entry word at its start.
        val nextNode = w.nodes[1]
        val arrived = TimelineCamera.ringPose(w, interp.sample(60_000.0))
        assertEquals(nextNode.slots[0].centerX, arrived.point.x, 1e-6)
        assertEquals(nextNode.y, arrived.point.y, 1e-6)
    }

    @Test
    fun curveTIsZeroInsideAPhraseAndOneAfterTheCurve() {
        val plan = planOf(lyric(0, 0, 4000, wordCount = 2), lyric(1, 4200, 8000, wordCount = 2))
        val w = world(plan)
        val interp = TimelineInterpolator(plan.phrases)
        var pos = 0.0
        while (pos <= 3200.0) {
            assertEquals(0.0, TimelineCamera.ringPose(w, interp.sample(pos)).curveT)
            pos += 100.0
        }
        // Walk through the transition: curveT is nondecreasing and visits between 0 and 1.
        var sawMiddle = false
        var previous = -1.0
        pos = 3800.0
        while (pos < 4200.0) {
            val t = TimelineCamera.ringPose(w, interp.sample(pos)).curveT
            assertTrue(t >= previous - 1e-9, "curveT went back at $pos ($t < $previous)")
            assertTrue(t in 0.0..1.0)
            if (t > 0.05 && t < 0.95) sawMiddle = true
            previous = t
            pos += 0.5
        }
        assertTrue(sawMiddle)
        // In the next phrase the ring is off the connector again.
        assertEquals(0.0, TimelineCamera.ringPose(w, interp.sample(4200.0)).curveT)
    }

    @Test
    fun theRingMovesAlongTheRealCurveLengthNotJumpingBetweenStages() {
        val plan = planOf(lyric(0, 0, 2000, wordCount = 1), lyric(1, 2300, 4000, wordCount = 1))
        val w = world(plan)
        val curve = w.connectorOf(0)!!
        val interp = TimelineInterpolator(plan.phrases)
        var pos = 0.0
        while (pos <= 4000.0) {
            val pose = TimelineCamera.ringPose(w, interp.sample(pos))
            if (pose.curveT > 0.0 && pose.curveT < 1.0) {
                val onCurve = curve.pointAt(pose.curveT)
                assertEquals(onCurve.x, pose.point.x, 1e-6)
                assertEquals(onCurve.y, pose.point.y, 1e-6)
            }
            pos += 0.25
        }
    }

    @Test
    fun overlappingPhrasesHandOverWithoutATeleport() {
        val plan = planOf(lyric(0, 0, 2000, wordCount = 3), lyric(1, 1000, 3000, wordCount = 2))
        val w = world(plan)
        val interp = TimelineInterpolator(plan.phrases)
        var previous: WorldPoint? = null
        var maxMove = 0.0
        var pos = 0.0
        while (pos <= 3000.0) {
            val p = TimelineCamera.ringPose(w, interp.sample(pos)).point
            previous?.let { maxMove = maxOf(maxMove, dist(it, p)) }
            previous = p
            pos += 1.0
        }
        assertTrue(maxMove < 20.0, "ring moved $maxMove dp in one millisecond on overlapping phrases")
    }
}
