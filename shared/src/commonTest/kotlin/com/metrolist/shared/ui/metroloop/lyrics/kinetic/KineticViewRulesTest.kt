// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): the pure rules of the Kinetic view.
package com.metrolist.shared.ui.metroloop.lyrics.kinetic

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.ui.metroloop.lyrics.core.LineAlign
import com.metrolist.shared.ui.metroloop.lyrics.core.LineTiming
import com.metrolist.shared.ui.metroloop.lyrics.core.LyricsMotionTokens
import com.metrolist.shared.ui.metroloop.lyrics.core.StyledLine
import com.metrolist.shared.ui.metroloop.lyrics.core.StyledRow
import com.metrolist.shared.ui.metroloop.lyrics.core.StyledWord
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class KineticViewRulesTest {
    private fun styled(
        words: List<StyledWord>,
        timing: LineTiming,
        start: Long,
        end: Long,
        text: String,
    ) = StyledLine(0, start, end, text, words, timing, null, LineAlign.START, false, null, null, null)

    // A line-only line: the planner guesses its words. Long enough to hold a boxed word.
    private val guessed =
        KineticPlanner
            .plan(
                listOf(
                    StyledRow.Line(
                        styled(emptyList(), LineTiming.LINE, 1000, 6000, "the river carries nothing home tonight again"),
                    ),
                ),
            ).single()

    private val real =
        KineticPlanner
            .plan(
                listOf(
                    StyledRow.Line(
                        styled(
                            listOf(
                                StyledWord("river", 1000, 2000, true, false),
                                StyledWord("carries", 2000, 3000, true, false),
                                StyledWord("home", 3000, 4000, false, false),
                            ),
                            LineTiming.WORD,
                            1000,
                            4000,
                            "river carries home",
                        ),
                    ),
                ),
            ).single()

    @Test
    fun pixelFitMatchesTheCellFitForWholeNumbers() {
        for (capacity in 1..30) {
            for (width in 0..90) {
                val cells = KineticRowFit.of(width, capacity)
                val px = kineticRowFitPx(width.toFloat(), capacity.toFloat())
                assertEquals(cells.lines, px.lines, "lines for $width in $capacity")
                assertEquals(cells.scale, px.scale, 1e-5f, "scale for $width in $capacity")
            }
        }
    }

    @Test
    fun pixelFitShrinksFirstThenWrapsAndNeverGoesBelowTheFloor() {
        assertEquals(KineticRowFit(1f, 1), kineticRowFitPx(300f, 300f))
        val slight = kineticRowFitPx(330f, 300f)
        assertEquals(1, slight.lines)
        assertEquals(300f / 330f, slight.scale, 1e-5f)
        val huge = kineticRowFitPx(2000f, 300f)
        assertEquals(KineticRowFit.MIN_SCALE, huge.scale)
        assertEquals(4, huge.lines) // 2000 x 0.55 = 1100 px over 300 px lines
        assertTrue(huge.scale * 2000f / huge.lines <= 300f + 0.01f)
    }

    @Test
    fun aTimedBoxGrowsWithTheEasedFillAndIsOpaque() {
        for (step in 0..20) {
            val fill = step / 20f
            val eased = KineticProgress.easeOutCubic(fill)
            assertEquals(eased, kineticBoxWidth(estimated = false, fill = fill), 1e-6f)
            assertEquals(if (eased > 0.01f) 1f else 0f, kineticBoxAlpha(estimated = false, fill = fill))
        }
        assertEquals(1f, kineticBoxWidth(false, 3f))
        assertEquals(0f, kineticBoxWidth(false, -1f))
    }

    @Test
    fun realWordsMoveOneAfterAnother() {
        val (river, carries) = real.tokens
        val at = 1500L
        assertTrue(kineticWordProgress(real, river, at, live = true) > 0.5f)
        assertEquals(0f, kineticWordProgress(real, carries, at, live = true))
        assertEquals(1f, kineticWordFill(real, river, at, active = true, done = false))
        assertEquals(0f, kineticWordFill(real, carries, at, active = true, done = false))
    }

    @Test
    fun theCascadeTrailsByDistanceAheadOfTheStartingFocusPlusOne() {
        assertEquals(1, kineticCascadeSteps(5, 5, true))
        assertEquals(0, kineticCascadeSteps(4, 5, true))
        assertEquals(0, kineticCascadeSteps(3, 5, true))
        assertEquals(3, kineticCascadeSteps(7, 5, true))
        assertEquals(LyricsMotionTokens.KINETIC_STAGGER_STEPS, kineticCascadeSteps(20, 5, true))
        assertEquals(1, kineticCascadeSteps(5, 5, false))
        assertEquals(0, kineticCascadeSteps(6, 5, false))
        assertEquals(4, kineticCascadeSteps(2, 5, false))
    }

    @Test
    fun browseReturnsAfterFourAndAHalfSecondsOnlyWhilePlaying() {
        assertFalse(kineticBrowseShouldEnd(4499, playing = true))
        assertTrue(kineticBrowseShouldEnd(4500, playing = true))
        assertFalse(kineticBrowseShouldEnd(60_000, playing = false))
    }

    @Test
    fun theAnchorIsTheMiddleOfTheFreeHeight() {
        val phone = resolveKineticMetrics(360f, 800f)
        // 112 dp top clearance, 108 dp bottom: 112 + (800 - 220) / 2.
        assertEquals(402f, kineticAnchorYDp(phone, 800f), 1e-4f)
        // A very short window keeps at least 180 dp of free height.
        assertEquals(112f + 90f, kineticAnchorYDp(phone, 300f), 1e-4f)
    }

    @Test
    fun theLastRowKeepsRoomForTheCursorButNotBelow110() {
        assertEquals(308f - 62f, kineticLastRowWidthDp(308f, 62f))
        assertEquals(110f, kineticLastRowWidthDp(150f, 62f))
    }

    @Test
    fun theDiscTurnsTwelveDegreesASecondAndNeverJumps() {
        assertEquals(12f, kineticDiscStepDegrees(1f / 60f) * 60f, 1e-4f)
        assertEquals(1.2f, kineticDiscStepDegrees(5f), 1e-6f)
        assertEquals(0f, kineticDiscStepDegrees(-1f))
    }

    @Test
    fun trackMorphHandsTheDiscOver() {
        assertEquals(1f, kineticMorphOutAlpha(0f))
        assertEquals(0f, kineticMorphOutAlpha(0.48f))
        assertEquals(1f, kineticMorphOutPhase(0.6f))
        assertEquals(0f, kineticMorphInAlpha(0.34f))
        assertEquals(1f, kineticMorphInAlpha(1f))
        assertEquals(1f, kineticMorphInProgress(1f))
    }

    @Test
    fun theDiscFitsTheLyricsAreaButNeverDropsBelowTheRecordedMinimum() {
        assertEquals(250f, kineticDiscFitDp(250f, 195f, 360f, 600f, 250f))
        assertEquals(300f, kineticDiscFitDp(400f, 195f, 300f, 600f, 250f))
        assertEquals(200f, kineticDiscFitDp(400f, 195f, 360f, 600f, 100f))
        // Too little room above or below: the disc keeps its recorded minimum and overflows the area, as the recorded one may.
        assertEquals(195f, kineticDiscFitDp(400f, 195f, 360f, 300f, 250f))
        assertEquals(195f, kineticDiscFitDp(400f, 195f, 360f, 200f, 250f))
        // Only the width can take it lower.
        assertEquals(150f, kineticDiscFitDp(400f, 195f, 150f, 600f, 300f))
    }

    @Test
    fun aClampedAnchorNeverMakesTheDiscDisappear() {
        val phone = resolveKineticMetrics(360f, 800f)
        val disc = resolveKineticDisc(phone, 360f, 800f)
        val windowAnchor = kineticAnchorYDp(phone, 800f) // 402
        // The area starts below the window anchor: the anchor would clamp to 0 and the old fit gave a 0 dp disc.
        val below = kineticAnchorInAreaDp(windowAnchor, 450f, 400f, disc.minDiameterDp)
        assertEquals(disc.minDiameterDp / 2f, below, 1e-4f)
        val belowDisc = kineticDiscFitDp(disc.diameterDp, disc.minDiameterDp, 360f, 400f, below)
        assertTrue(belowDisc >= disc.minDiameterDp && belowDisc >= 195f, "disc $belowDisc")
        // The area ends above it.
        val above = kineticAnchorInAreaDp(windowAnchor, 0f, 300f, disc.minDiameterDp)
        assertEquals(300f - disc.minDiameterDp / 2f, above, 1e-4f)
        assertTrue(kineticDiscFitDp(disc.diameterDp, disc.minDiameterDp, 360f, 300f, above) >= 195f)
        // An area shorter than the disc: the anchor sits in its middle and the disc keeps its minimum.
        val short = kineticAnchorInAreaDp(windowAnchor, 450f, 150f, disc.minDiameterDp)
        assertEquals(75f, short, 1e-4f)
        assertTrue(kineticDiscFitDp(disc.diameterDp, disc.minDiameterDp, 360f, 150f, short) >= 195f)
        // Inside the area the recorded anchor is kept as it is.
        assertEquals(402f - 84f, kineticAnchorInAreaDp(windowAnchor, 84f, 500f, disc.minDiameterDp), 1e-4f)
    }

    @Test
    fun aMovingAreaIsCorrectedOnlyOnceItHasStopped() =
        runTest {
            // One anchor value per frame: the sheet opens over three frames, then the area stays still.
            val frames = ArrayDeque(listOf(120f, 140f, 160f, 160f, 160f, 999f))
            var anchor = 100f
            var waited = 0
            val settled =
                awaitKineticAnchorSettled({ anchor }, {
                    waited++
                    anchor = frames.removeFirst()
                })
            assertEquals(160f, settled)
            assertEquals(5, waited) // three frames of motion, then the two still frames; the correction runs once, after them.
            // An anchor that does not move settles after exactly the still frames.
            var still = 0
            assertEquals(300f, awaitKineticAnchorSettled({ 300f }, { still++ }))
            assertEquals(KineticViewSpec.ANCHOR_SETTLE_FRAMES, still)
        }

    @Test
    fun resumingWhileBrowsingWaitsTheFullIdleTime() {
        // Drag ends while playing, the user pauses at 1 s and resumes at 30 s: the list returns 4.5 s after the resume.
        val idle = KineticBrowseIdle(playing = true)
        assertFalse(idle.shouldEnd(1_000, playing = false))
        assertFalse(idle.shouldEnd(30_000, playing = false))
        assertFalse(idle.shouldEnd(30_100, playing = true))
        assertFalse(idle.shouldEnd(34_500, playing = true))
        assertTrue(idle.shouldEnd(34_600, playing = true))
        // Playing all along: 4.5 s from the end of the drag.
        val playing = KineticBrowseIdle(playing = true)
        assertFalse(playing.shouldEnd(4_400, playing = true))
        assertTrue(playing.shouldEnd(4_500, playing = true))
        // Paused at the end of the drag, resumed at 10 s.
        val paused = KineticBrowseIdle(playing = false)
        assertFalse(paused.shouldEnd(10_000, playing = true))
        assertFalse(paused.shouldEnd(14_400, playing = true))
        assertTrue(paused.shouldEnd(14_500, playing = true))
    }

    @Test
    fun aMoveEndsWithTheRecordedFinalCorrection() {
        val items = listOf(KineticItemBounds(3, 100f, 50f)) // centre 125
        assertSame(KineticScrollMove.None, planKineticSettle(3, items, 109f)) // 16 px: close enough
        assertEquals(KineticScrollMove.Animate(17f, 180, 180), planKineticSettle(3, items, 108f))
        assertEquals(KineticScrollMove.Animate(-25f, 180, 180), planKineticSettle(3, items, 150f))
        assertSame(KineticScrollMove.None, planKineticSettle(4, items, 0f)) // not composed: nothing to measure
    }

    @Test
    fun textSizeScalesAndBreaksRowsSooner() {
        assertEquals(1f, kineticSizeScale(36f))
        assertEquals(KineticViewSpec.MAX_SIZE_SCALE, kineticSizeScale(200f))
        assertEquals(KineticViewSpec.MIN_SIZE_SCALE, kineticSizeScale(4f))
        assertEquals(16, kineticMaxCharsPerRow(16, 1f))
        assertEquals(12, kineticMaxCharsPerRow(16, 1.333f))
        assertEquals(20, kineticMaxCharsPerRow(16, 0.8f))
    }

    @Test
    fun theCursorGrowsFromSevenToItsMaximum() {
        assertEquals(7f, kineticCursorWidthDp(0f, 52f))
        assertEquals(52f, kineticCursorWidthDp(1f, 52f))
        assertEquals(29.5f, kineticCursorWidthDp(0.5f, 52f), 1e-5f)
        assertEquals(52f, kineticCursorWidthDp(2f, 52f))
    }

    private fun word(
        text: String,
        start: Double,
        end: Double,
    ) = WordTimestamp(text, start, end, hasTrailingSpace = true)

    private val japanese =
        LyricsEntry(
            time = 1000,
            text = "夜の川",
            words = listOf(word("夜の", 1.0, 1.5), word("川", 1.5, 2.0)),
            romanizedText = "yoru no kawa",
            romanizedWords = listOf(word("yoru no", 1.0, 1.5), WordTimestamp("kawa", 1.5, 2.0, hasTrailingSpace = false)),
        )

    @Test
    fun romanizeAsMainSwapsTheTextAndTheTimedWords() {
        val shown = kineticDisplayEntries(listOf(japanese), romanizationOn = true, romanizeAsMain = true).single()
        assertEquals("yoru no kawa", shown.text)
        assertEquals(japanese.romanizedWords, shown.words)
        assertEquals(japanese.time, shown.time)
    }

    @Test
    fun romanizationWithoutTimedWordsBecomesALineOnlyLine() {
        val entry = japanese.copy(romanizedWords = null)
        val shown = kineticDisplayEntries(listOf(entry), romanizationOn = true, romanizeAsMain = true).single()
        assertEquals("yoru no kawa", shown.text)
        assertEquals(null, shown.words)
    }

    @Test
    fun entriesStayAsTheyAreUnlessRomanizeAsMainApplies() {
        val list = listOf(japanese)
        assertSame(list, kineticDisplayEntries(list, romanizationOn = false, romanizeAsMain = true))
        assertSame(list, kineticDisplayEntries(list, romanizationOn = true, romanizeAsMain = false))
        val plain = LyricsEntry(time = 0, text = "hello", romanizedText = "hello")
        assertSame(plain, kineticDisplayEntries(listOf(plain), true, true).single())
        val none = LyricsEntry(time = 0, text = "hello")
        assertSame(none, kineticDisplayEntries(listOf(none), true, true).single())
    }

    // ---- T100: edge fade, pop, cursor, instrumental bars and dark edges ------------------------------------------------

    @Test
    fun kineticEdgeFadeStopsAreStrictlyIncreasingForEveryHeightAndBarSize() {
        val bars =
            listOf(
                listOf(0f, 64f, 68f, 36f),
                listOf(24f + 34f, 112f + 64f, 108f + 68f, 24f + 36f),
                listOf(500f, 600f, 700f, 300f),
                listOf(-10f, 0f, 0f, -20f),
                listOf(4000f, 5000f, 5000f, 4000f),
            )
        for (height in listOf(200f, 320f, 600f, 1000f, 2000f)) {
            for ((i, bar) in bars.withIndex()) {
                val stops = kineticEdgeFadeStops(height, bar[0], bar[1], bar[2], bar[3])
                assertEquals(4, stops.size)
                for (v in stops) assertTrue(v.isFinite() && v > 0f && v < 1f, "height $height bar $i stop $v")
                assertTrue(stops[0] < stops[1], "height $height bar $i ${stops.toList()}")
                assertTrue(stops[1] < stops[2], "height $height bar $i ${stops.toList()}")
                assertTrue(stops[2] < stops[3], "height $height bar $i ${stops.toList()}")
            }
        }
    }

    @Test
    fun kineticEdgeFadesShrinkSmoothlyAtSplitScreenHeightsAndKeepAReadableBand() {
        var previous: FloatArray? = null
        var maxJump = 0f
        for (height in 300..400) {
            val h = height.toFloat()
            val stops = kineticEdgeFadeStops(h, 24f + 34f, 112f + 64f, 108f + 68f, 24f + 36f)
            for (i in 0 until 3) assertTrue(stops[i] < stops[i + 1], "stops ${stops.toList()} at $h")
            assertTrue(stops[2] - stops[1] >= 0.15f, "readable band ${stops[2] - stops[1]} at $h")
            previous?.let { p -> for (i in 0 until 4) maxJump = maxOf(maxJump, abs(stops[i] - p[i])) }
            previous = stops
        }
        assertTrue(maxJump < 0.02f, "edge fade jumped $maxJump per dp near split screen")
    }

    @Test
    fun kineticBottomFadeMatchesTheTopFadeAtEveryClearanceAndHeight() {
        for (height in listOf(200f, 350f, 600f, 1000f, 2000f)) {
            for (top in listOf(0f, 112f, 160f)) {
                for (bottom in listOf(0f, 108f, 160f)) {
                    val stops = kineticEdgeFadeStopsForPane(height, 24f, top, bottom, 24f)
                    val topLength = stops[1] - stops[0]
                    val bottomLength = stops[3] - stops[2]
                    assertEquals(topLength, bottomLength, 1e-4f, "height $height top $top bottom $bottom stops ${stops.toList()}")
                }
            }
        }
    }

    @Test
    fun kineticEdgeFadeStopsUseTheBarAreasAndKeepTheFadeAtTheEdges() {
        val stops = kineticEdgeFadeStops(800f, 24f + 34f, 112f + 64f, 108f + 68f, 24f + 36f)
        assertTrue(stops[0] > 0.05f && stops[1] < 0.35f, "top ${stops[0]}, ${stops[1]}")
        assertTrue(stops[2] > 0.65f && stops[3] < 0.97f, "bottom ${stops[2]}, ${stops[3]}")
        // Degenerate sizes do not throw or collapse the stops.
        val zero = kineticEdgeFadeStops(0f, 0f, 0f, 0f, 0f)
        for (i in 0 until 3) assertTrue(zero[i] < zero[i + 1])
        val nan = kineticEdgeFadeStops(Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN)
        for (i in 0 until 3) assertTrue(nan[i].isFinite() && nan[i] < nan[i + 1])
    }

    @Test
    fun thePopIsAGentleSmoothHumpThatEndsExactlyAtNormalSize() {
        assertEquals(1f, kineticPopScale(0.3f, live = false))
        assertEquals(1f, kineticPopScale(0f, live = true))
        assertEquals(1f, kineticPopScale(1f, live = true))
        assertEquals(1f, kineticPopScale(3f, live = true))
        assertEquals(1f, kineticPopScale(Float.NaN, live = true))
        var previous = kineticPopScale(0f, live = true)
        var peak = previous
        var maxStep = 0f
        for (step in 1..500) {
            val progress = step / 500f
            val scale = kineticPopScale(progress, live = true)
            assertTrue(scale.isFinite() && scale >= 0.98f && scale <= 1.2f, "scale $scale at $progress")
            peak = maxOf(peak, scale)
            maxStep = maxOf(maxStep, abs(scale - previous))
            previous = scale
        }
        assertTrue(peak > 1.01f, "the pop is visible ($peak)")
        assertTrue(maxStep < 0.01f, "the pop is smooth ($maxStep per step)")
        // No jump at the end of the pop.
        assertTrue(abs(kineticPopScale(0.999f, live = true) - 1f) < 1e-3f)
    }

    @Test
    fun popAmountUsesTheDipFactorAndDrivesAlphaAndRise() {
        for (p in listOf(0f, 0.1f, 0.3f, 0.6f, 1f)) {
            assertEquals(0f, kineticPopAmount(p, live = true, dip = 0f))
            assertEquals(0f, kineticPopAmount(p, live = false, dip = 1f))
            val a = kineticPopAmount(p, live = true, dip = 1f)
            assertTrue(a.isFinite() && a in 0f..1f, "amount $a at $p")
        }
        var peak = 0f
        for (step in 0..200) peak = maxOf(peak, kineticPopAmount(step / 200f, live = true, dip = 1f))
        assertTrue(peak > 0.4f, "amount peaks ($peak)")
        for (amount in listOf(0f, 0.25f, 0.5f, 1f)) {
            val alpha = kineticPopAlpha(amount)
            assertTrue(alpha.isFinite() && alpha in 0.3f..1f, "alpha $alpha")
            val rise = kineticPopRiseDp(amount, connector = false)
            val riseConnector = kineticPopRiseDp(amount, connector = true)
            assertTrue(rise.isFinite() && rise >= 0f && rise <= 12f)
            assertTrue(riseConnector.isFinite() && riseConnector >= 0f && riseConnector <= rise + 1e-6f)
        }
        assertEquals(1f, kineticPopAlpha(0f))
        assertEquals(0f, kineticPopRiseDp(0f, connector = false))
        assertTrue(kineticPopAlpha(Float.NaN).let { it.isFinite() })
    }

    @Test
    fun theCursorProgressFollowsTheActiveBlockAndIsFullWhenDone() {
        for (p in listOf(999L, 1000L, 1500L, 2500L, 4000L, 9000L)) {
            assertEquals(KineticProgress.cursorProgress(real, p), kineticCursorProgress(real, p, active = true, done = false), 1e-6f)
            assertEquals(1f, kineticCursorProgress(real, p, active = false, done = true))
            assertEquals(0f, kineticCursorProgress(real, p, active = false, done = false))
        }
        assertEquals(
            KineticProgress.cursorProgress(guessed, 2500),
            kineticCursorProgress(guessed, 2500, active = true, done = false),
            1e-6f,
        )
    }

    @Test
    fun instrumentalBarsFillInTurnAndMoveCalmly() {
        for (bar in 0 until 5) {
            assertEquals(0f, kineticInstrumentalBarFill(bar, 0f))
            assertEquals(1f, kineticInstrumentalBarFill(bar, 1f))
            var previous = -1f
            for (step in 0..100) {
                val fill = kineticInstrumentalBarFill(bar, step / 100f)
                assertTrue(fill.isFinite() && fill in 0f..1f)
                assertTrue(fill >= previous - 1e-6f)
                previous = fill
            }
        }
        val mid = (0 until 5).map { kineticInstrumentalBarFill(it, 0.5f) }
        assertEquals(mid.sortedDescending(), mid, "earlier bars are at least as full: $mid")
        assertTrue(mid.first() > mid.last(), "bars fill in turn: $mid")
        assertEquals(0f, kineticInstrumentalBarFill(2, Float.NaN))

        for (bar in 0 until 5) {
            for (clock in listOf(0L, 100L, 777L, 4000L)) {
                for (fill in listOf(0f, 0.3f, 1f)) {
                    val h = kineticInstrumentalBarHeight(bar, clock, fill, moving = true)
                    assertTrue(h.isFinite() && h in 0f..1f, "height $h")
                    val still = kineticInstrumentalBarHeight(bar, clock, fill, moving = false)
                    assertTrue(still.isFinite() && still in 0f..1f)
                    assertEquals(still, kineticInstrumentalBarHeight(bar, clock + 500L, fill, moving = false))
                }
            }
            val moving = (0..6).map { kineticInstrumentalBarHeight(bar, it * 300L, 0.5f, moving = true) }.distinct().size
            assertTrue(moving > 1, "bar $bar should move with the clock")
            assertTrue(kineticInstrumentalBarHeight(bar, Long.MAX_VALUE, 0.5f, moving = true).isFinite())
        }
        for (fill in listOf(0f, 0.5f, 1f, 2f, -1f)) {
            val a = kineticInstrumentalBarAlpha(fill)
            assertTrue(a.isFinite() && a in 0f..1f)
        }
        assertTrue(kineticInstrumentalBarAlpha(1f) > kineticInstrumentalBarAlpha(0f))
        assertTrue(kineticInstrumentalBarAlpha(Float.NaN).isFinite())
    }

    @Test
    fun theDarkEdgesCoverTheSystemBarsAndFadeIntoTheStage() {
        val cases = listOf(0f to 0f, 24f to 24f, 44f to 16f, 300f to 300f)
        for ((status, nav) in cases) {
            val s = kineticEdgeShadows(status, nav, topClearanceDp = 112f, bottomClearanceDp = 108f)
            assertTrue(s.topHeightDp > status, "top height ${s.topHeightDp} with status $status")
            assertTrue(s.bottomHeightDp > nav, "bottom height ${s.bottomHeightDp} with nav $nav")
            assertTrue(s.topSolidEnd in 0f..1f && s.topSoftEnd in 0f..1f, "top ${s.topSolidEnd}, ${s.topSoftEnd}")
            assertTrue(s.bottomSoftStart in 0f..1f && s.bottomSolidStart in 0f..1f, "bottom ${s.bottomSoftStart}, ${s.bottomSolidStart}")
            assertTrue(s.topSolidEnd < s.topSoftEnd, "top stops ${s.topSolidEnd}, ${s.topSoftEnd}")
            assertTrue(s.bottomSoftStart < s.bottomSolidStart, "bottom stops ${s.bottomSoftStart}, ${s.bottomSolidStart}")
            // Solid black covers the system bar itself.
            assertTrue(s.topSolidEnd * s.topHeightDp >= status - 1e-3f)
            assertTrue(s.bottomSolidStart * s.bottomHeightDp <= s.bottomHeightDp - nav + 1e-3f)
            assertTrue(s.topSolidEnd > 0f && s.topSoftEnd < 1f)
            assertTrue(s.bottomSoftStart > 0f && s.bottomSolidStart < 1f)
        }
        val more = kineticEdgeShadows(24f, 24f, 112f, 108f)
        val less = kineticEdgeShadows(0f, 0f, 112f, 108f)
        assertTrue(more.topHeightDp > less.topHeightDp && more.bottomHeightDp > less.bottomHeightDp)
        // The opaque shadow covers the player's header and controls as well as the system bars.
        assertTrue(more.topSolidEnd * more.topHeightDp >= 112f + 24f - 1e-3f, "top shadow does not cover the header")
        assertTrue((1f - more.bottomSolidStart) * more.bottomHeightDp >= 108f + 24f - 1e-3f, "bottom shadow does not cover controls")
        val noBars = kineticEdgeShadows(0f, 0f, 112f, 108f)
        assertTrue(noBars.topSolidEnd * noBars.topHeightDp >= 112f - 1e-3f)
        assertTrue((1f - noBars.bottomSolidStart) * noBars.bottomHeightDp >= 108f - 1e-3f)
        val nan = kineticEdgeShadows(Float.NaN, Float.NaN, Float.NaN, Float.NaN)
        assertTrue(
            nan.topHeightDp.isFinite() && nan.topSolidEnd.isFinite() && nan.topSoftEnd.isFinite() &&
                nan.bottomHeightDp.isFinite() && nan.bottomSoftStart.isFinite() && nan.bottomSolidStart.isFinite(),
        )
    }

    // MetroLoop: T131 Pixel 7 Pro sideways: 891 x 411, status bar 24, gesture bar 16
    @Test
    fun sidewaysTheDarkEdgesFadeSoftlyAndStillCoverTheBars() {
        for ((height, nav) in listOf(411f to 16f, 360f to 48f)) {
            val m = resolveKineticMetrics(891f, height, statusTopDp = 24f, navBottomDp = nav)
            val s = kineticEdgeShadows(24f, nav, m.topClearanceDp, m.bottomClearanceDp, landscapeHeightDp = height)
            // the middle of the window stays clear
            assertTrue(s.topHeightDp <= height / 2f && s.bottomHeightDp <= height / 2f)
            val top = s.topStops.map { (at, alpha) -> at * s.topHeightDp to alpha }
            val bottom = s.bottomStops.map { (at, alpha) -> at * s.bottomHeightDp to alpha }
            for (edge in listOf(top, bottom)) {
                for ((from, to) in edge.zipWithNext()) {
                    assertTrue(to.first >= from.first, "stops out of order: $edge")
                    // no step a viewer reads as a line: at most 1.4% of black per dp (the recorded steps reach 5% here)
                    assertTrue(abs(to.second - from.second) <= 0.014f * (to.first - from.first) + 1e-4f, "hard edge at $height: $edge")
                }
            }
            assertEquals(0f, top.last().second)
            assertEquals(0f, bottom.first().second)
            assertTrue(top.filter { it.first <= 24f }.all { it.second == 1f }, "status bar at $height")
            assertTrue(bottom.filter { it.first >= s.bottomHeightDp - nav }.all { it.second == 1f }, "gesture bar at $height")
        }
    }

    @Test
    fun uprightTheDarkEdgesKeepTheirRecordedThreeSteps() {
        val s = kineticEdgeShadows(24f, 16f, 112f, 108f)
        val soft = KineticViewSpec.EDGE_SHADOW_SOFT_ALPHA
        assertEquals(listOf(0f to 1f, s.topSolidEnd to 1f, s.topSoftEnd to soft, 1f to 0f), s.topStops)
        assertEquals(listOf(0f to 0f, s.bottomSoftStart to soft, s.bottomSolidStart to 1f, 1f to 1f), s.bottomStops)
        assertEquals(24f + 112f + 64f, s.topHeightDp)
        assertEquals(16f + 108f + 76f, s.bottomHeightDp)
    }

    @Test
    fun sidewaysTheFocusLineStaysInTheUnfadedBand() {
        val m = resolveKineticMetrics(891f, 411f, statusTopDp = 24f, navBottomDp = 16f)
        val stops = kineticEdgeFadeStopsForPane(411f, 24f, m.topClearanceDp, m.bottomClearanceDp, 16f)
        val anchor = kineticAnchorYDp(m, 411f)
        assertTrue(anchor - stops[1] * 411f >= 30f && stops[2] * 411f - anchor >= 30f, "anchor $anchor in ${stops.toList()}")
    }

    @Test
    fun sidewaysTheDiscShrinksToAShortLyricsAreaUprightItKeepsItsMinimum() {
        val wide = resolveKineticMetrics(640f, 360f)
        val disc = resolveKineticDisc(wide, 640f, 360f)
        val floor = kineticDiscFloorDp(wide, disc)
        assertEquals(120f, kineticDiscFitDp(disc.diameterDp, floor, 320f, 120f, 60f))
        val upright = resolveKineticMetrics(360f, 800f)
        val tall = resolveKineticDisc(upright, 360f, 800f)
        assertEquals(tall.minDiameterDp, kineticDiscFloorDp(upright, tall))
    }
}
