// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): Kinetic word progress.
package com.metrolist.shared.ui.metroloop.lyrics.kinetic

import com.metrolist.shared.ui.metroloop.lyrics.core.LineAlign
import com.metrolist.shared.ui.metroloop.lyrics.core.LineTiming
import com.metrolist.shared.ui.metroloop.lyrics.core.StyledLine
import com.metrolist.shared.ui.metroloop.lyrics.core.StyledRow
import com.metrolist.shared.ui.metroloop.lyrics.core.StyledWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KineticProgressTest {
    private fun styled(
        words: List<StyledWord>,
        timing: LineTiming,
        start: Long,
        end: Long,
        text: String,
    ) = StyledLine(0, start, end, text, words, timing, null, LineAlign.START, false, null, null, null)

    // "one two three" at 1000..4000, one second each, real timing
    private val real =
        KineticPlanner
            .plan(
                listOf(
                    StyledRow.Line(
                        styled(
                            listOf(
                                StyledWord("one", 1000, 2000, true, false),
                                StyledWord("two", 2000, 3000, true, false),
                                StyledWord("three", 3000, 4000, false, false),
                            ),
                            LineTiming.WORD,
                            1000,
                            4000,
                            "one two three",
                        ),
                    ),
                ),
            ).single()

    private val guessed =
        KineticPlanner
            .plan(listOf(StyledRow.Line(styled(emptyList(), LineTiming.LINE, 1000, 4000, "one two three"))))
            .single()

    private fun near(
        expected: Float,
        actual: Float,
    ) = assertEquals(expected, actual, 0.001f)

    @Test
    fun theCursorOfAnEstimatedLineGrowsAtASteadySpeed() {
        near(0f, KineticProgress.cursorProgress(guessed, 1000))
        near(0.25f, KineticProgress.cursorProgress(guessed, 1750))
        near(0.5f, KineticProgress.cursorProgress(guessed, 2500))
        near(0.75f, KineticProgress.cursorProgress(guessed, 3250))
        near(1f, KineticProgress.cursorProgress(guessed, 4000))
        near(1f, KineticProgress.cursorProgress(guessed, 9000))
    }

    @Test
    fun theCursorOfARealLineMovesSmoothlyFromStartToEnd() {
        near(0f, KineticProgress.cursorProgress(real, 500))
        near(0f, KineticProgress.cursorProgress(real, 1000))
        near(0.5f, KineticProgress.cursorProgress(real, 2500)) // halfway through the line, halfway along the pill
        near(1f, KineticProgress.cursorProgress(real, 4000))
        near(1f, KineticProgress.cursorProgress(real, 9000))
        var previous = 0f
        var windowStart = 0f
        for (position in 1000L..4000L step 50L) {
            val value = KineticProgress.cursorProgress(real, position)
            assertTrue(value >= previous - 1e-6f, "dips at $position")
            assertTrue(value - previous <= 0.04f, "jumps ${value - previous} at $position")
            if ((position - 1000L) % 500L == 0L) {
                if (position > 1000L) assertTrue(value - windowStart >= 0.1f, "stalls before $position")
                windowStart = value
            }
            previous = value
        }
    }

    @Test
    fun wordFlowCountsFinishedWordsPlusThePartOfTheCurrentOne() {
        near(0f, KineticProgress.wordFlow(real, 999))
        near(0f, KineticProgress.wordFlow(real, 1000))
        near(1f / 6f, KineticProgress.wordFlow(real, 1500))
        near(1f / 3f, KineticProgress.wordFlow(real, 2000))
        near(5f / 6f, KineticProgress.wordFlow(real, 3500))
        near(1f, KineticProgress.wordFlow(real, 5000))
    }

    @Test
    fun theRecordedWordLookThresholdsAreExposed() {
        assertTrue(KineticProgress.boxedTextOnAccent(0.36f, 0.43f))
        assertFalse(KineticProgress.boxedTextOnAccent(0.35f, 0.9f))
        assertFalse(KineticProgress.boxedTextOnAccent(0.9f, 0.42f))
        assertTrue(KineticProgress.outlineLit(0.21f, 0.16f))
        assertFalse(KineticProgress.outlineLit(0.2f, 0.9f))
        assertFalse(KineticProgress.outlineLit(0.9f, 0.15f))
        assertEquals(160, KineticProgress.HIGHLIGHT_EXIT_ACTIVE_MS)
        assertEquals(360, KineticProgress.HIGHLIGHT_EXIT_IDLE_MS)
    }

    @Test
    fun blockProgressUsesAMinimumLengthForVeryShortBlocks() {
        val tiny =
            KineticPlanner
                .plan(
                    listOf(StyledRow.Line(styled(listOf(StyledWord("hi", 0, 50, false, false)), LineTiming.WORD, 0, 50, "hi"))),
                ).single()
        near(0.5f, KineticProgress.blockProgress(tiny, 150))
    }

    @Test
    fun theActiveWordIsTheLastOneThatHasStarted() {
        assertEquals(-1, KineticProgress.activeTokenIndex(real, 999))
        assertEquals(0, KineticProgress.activeTokenIndex(real, 1000))
        assertEquals(1, KineticProgress.activeTokenIndex(real, 2500))
        assertEquals(2, KineticProgress.activeTokenIndex(real, 99_000))
    }

    @Test
    fun easeOutCubicIsClampedAndMonotone() {
        near(0f, KineticProgress.easeOutCubic(-1f))
        near(1f, KineticProgress.easeOutCubic(2f))
        near(0.875f, KineticProgress.easeOutCubic(0.5f))
    }

    // ---- T100: word progress and fill progress --------------------------------------------------------------------------

    private fun wordBlock(vararg spans: Pair<Long, Long>): KineticBlock {
        val words =
            spans.mapIndexed { i, (start, end) ->
                StyledWord("w$i", start, end, trailingSpace = i < spans.lastIndex, estimated = false)
            }
        val start = spans.first().first
        val end = spans.last().second
        return KineticPlanner
            .plan(listOf(StyledRow.Line(styled(words, LineTiming.WORD, start, end, "w"))))
            .single()
    }

    @Test
    fun anEstimatedBlockLightsTogetherAsLineLight() {
        for (position in listOf(0L, 500L, 1000L, 1200L, 1400L, 4000L, 9000L)) {
            val expected = KineticProgress.lineLight(guessed, position)
            assertEquals(expected, KineticProgress.wordProgress(guessed, guessed.tokens[0], position), 1e-6f)
            assertEquals(expected, KineticProgress.fillProgress(guessed, guessed.tokens[1], position), 1e-6f)
        }
    }

    @Test
    fun wordProgressIsBoundedMonotonicAndFullyLitByTheWordsEnd() {
        val spans = listOf(1000L to 2000L, 2000L to 2060L, 2060L to 2060L, 4000L to 5000L)
        val block = wordBlock(*spans.toTypedArray())
        for ((index, token) in block.tokens.withIndex()) {
            var previous = 0f
            for (position in (token.startMs - 500L)..(token.endMs + 500L)) {
                val p = KineticProgress.wordProgress(block, token, position)
                assertTrue(p.isFinite() && p in 0f..1f, "word $index at $position: $p")
                assertTrue(p >= previous - 1e-6f, "word $index went back at $position")
                previous = p
            }
            assertEquals(0f, KineticProgress.wordProgress(block, token, token.startMs - 500L), "before ${token.startMs}")
            assertEquals(1f, KineticProgress.wordProgress(block, token, token.endMs), "at the end of word $index")
            assertEquals(1f, KineticProgress.wordProgress(block, token, token.endMs + 500L))
        }
        // Early in a word it is lit part of the way, not all at once.
        val first = block.tokens[0]
        val halfway = KineticProgress.wordProgress(block, first, 1500L)
        assertTrue(halfway > 0.2f && halfway < 0.95f, "halfway $halfway")
    }

    @Test
    fun fillProgressReachesFullByTheWordEndForEveryLength() {
        val spans = listOf(1000L to 1010L, 2000L to 2000L, 3000L to 3050L, 4000L to 4200L, 5000L to 6500L)
        for ((index, span) in spans.withIndex()) {
            val block = wordBlock(span)
            val token = block.tokens[0]
            var previous = 0f
            for (position in (token.startMs - 400L)..(token.endMs + 400L)) {
                val f = KineticProgress.fillProgress(block, token, position)
                assertTrue(f.isFinite() && f in 0f..1f, "span $index at $position: $f")
                assertTrue(f >= previous - 1e-6f, "span $index went back at $position")
                previous = f
            }
            assertEquals(1f, KineticProgress.fillProgress(block, token, token.endMs), "span $index not full by its end ${token.endMs}")
            assertEquals(1f, KineticProgress.fillProgress(block, token, token.endMs + 100L))
            assertEquals(0f, KineticProgress.fillProgress(block, token, token.startMs - 1000L))
            // A very short word still gets a visible, gradual fill before its end.
            var sawPartial = false
            var p = token.startMs - 600L
            while (p <= token.endMs) {
                val f = KineticProgress.fillProgress(block, token, p)
                if (f > 0.1f && f < 0.9f) sawPartial = true
                p++
            }
            assertTrue(sawPartial, "span $index flashed instantly")
        }
    }
}
