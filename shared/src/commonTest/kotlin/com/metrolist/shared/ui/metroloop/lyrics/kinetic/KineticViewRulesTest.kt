// MetroLoop (Metrolist fork), GPL-3.0.
// Behaviour after Obsidian Music v3.5.1 by Varun (github.com/Varun7009): the pure rules of the Kinetic view (T27).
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
        assertTrue(kineticWordProgress(real, river, at, live = true) > KineticViewSpec.POP_SCALE_END)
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
}
