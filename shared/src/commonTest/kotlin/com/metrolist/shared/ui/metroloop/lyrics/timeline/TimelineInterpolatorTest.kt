// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): Timeline playback samples, gaps, ties and overlap behaviour.
package com.metrolist.shared.ui.metroloop.lyrics.timeline

import com.metrolist.shared.ui.metroloop.lyrics.core.LineTiming
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimelineInterpolatorTest {
    private fun phrase(
        index: Int,
        start: Long,
        end: Long,
        words: List<TimelineWord>,
        instrumental: Boolean = false,
    ) = TimelinePhrase(
        index = index,
        startMs = start,
        endMs = end,
        text = if (instrumental) "" else words.joinToString(" ") { it.text },
        words = words,
        kind = if (instrumental) TimelinePhraseKind.INSTRUMENTAL else TimelinePhraseKind.LYRIC,
        timing = if (instrumental) null else LineTiming.WORD,
        isBackground = false,
        isRtl = false,
        sourceIndex = if (instrumental) null else index,
    )

    private fun assertFiniteInRange(
        s: TimelinePlaybackSample,
        at: String,
    ) {
        assertTrue(s.activeWordFraction.isFinite() && s.activeWordFraction in 0f..1f, "$at word fraction ${s.activeWordFraction}")
        assertTrue(s.wordGlideFraction.isFinite() && s.wordGlideFraction in 0f..1f, "$at glide ${s.wordGlideFraction}")
        assertTrue(s.phraseRailFraction.isFinite() && s.phraseRailFraction in 0f..1f, "$at rail ${s.phraseRailFraction}")
        assertTrue(s.connectorFraction.isFinite() && s.connectorFraction in 0f..1f, "$at connector ${s.connectorFraction}")
    }

    @Test
    fun emptyPhrasesGiveTheLeadIn() {
        val s = TimelineInterpolator(emptyList()).sample(5000.0)
        assertTrue(s.isLeadInBeforeStart)
        assertEquals(TimelinePlaybackSample.LeadIn, s)
    }

    @Test
    fun beforeTheFirstPhraseTheRingWaitsOnTheFirstWord() {
        val plan = planOf(lyric(0, 2000, 5000), lyric(1, 6000, 8000))
        val interp = TimelineInterpolator(plan.phrases)
        for (pos in listOf(0.0, 1000.0, 1999.0)) {
            val s = interp.sample(pos)
            assertTrue(s.isLeadInBeforeStart)
            assertEquals(0, s.activePhraseIndex)
            assertEquals(0, s.activeWordIndex)
            assertEquals(0f, s.activeWordFraction)
            assertEquals(0f, s.wordGlideFraction)
            assertEquals(0f, s.phraseRailFraction)
            assertEquals(0f, s.connectorFraction)
            assertFiniteInRange(s, "lead-in $pos")
        }
        // NaN is treated as the start of the song.
        assertTrue(interp.sample(Double.NaN).isLeadInBeforeStart)
    }

    @Test
    fun wordFractionAndGlideRunFromWordStartToNextWordStart() {
        val words = listOf(tword("a", 1000, 2000, 0), tword("b", 2000, 2600, 1), tword("c", 3000, 4000, 2))
        val plan = planOf(phrase(0, 1000, 4000, words))
        val interp = TimelineInterpolator(plan.phrases)
        val atStart = interp.sample(1000.0)
        assertEquals(0, atStart.activeWordIndex)
        assertEquals(0f, atStart.activeWordFraction)
        assertEquals(0f, atStart.wordGlideFraction)
        assertEquals(1, atStart.nextWordIndex)
        assertFalse(atStart.isLeadInBeforeStart)

        val halfWord = interp.sample(1500.0)
        assertEquals(0, halfWord.activeWordIndex)
        assertEquals(0.5f, halfWord.activeWordFraction, 1e-6f)
        assertEquals(0.5f, halfWord.wordGlideFraction, 1e-6f) // start 1000 to next start 2000
        assertEquals(0f, halfWord.connectorFraction)

        // The word has ended at 2000? No: a ends at 2000. In the pause after b (ends 2600) the active word is still b
        // and its glide continues until c starts at 3000.
        val inPause = interp.sample(2800.0)
        assertEquals(1, inPause.activeWordIndex)
        assertEquals(1f, inPause.activeWordFraction)
        assertEquals(0.8f, inPause.wordGlideFraction, 1e-6f) // (2800 - 2000) / (3000 - 2000)
        assertEquals(2, inPause.nextWordIndex)
        assertEquals(0f, inPause.connectorFraction)

        val atC = interp.sample(3000.0)
        assertEquals(2, atC.activeWordIndex)
        assertEquals(0f, atC.activeWordFraction)
        assertEquals(0f, atC.wordGlideFraction)
        assertEquals(0f, atC.connectorFraction)
        assertTrue(atC.phraseRailFraction < 1f, "the rail should still be travelling through the last word")
        assertEquals(2f / 3f, atC.phraseRailFraction, 1e-6f)
        // The rail follows real word times and reaches the end of the track only at the last word's end.
        assertEquals(5f / 6f, interp.sample(3500.0).phraseRailFraction, 1e-6f)
        assertEquals(1f, interp.sample(4000.0).phraseRailFraction, 1e-6f)

        var pos = 1000.0
        while (pos <= 4000.0) {
            assertFiniteInRange(interp.sample(pos), "pos $pos")
            pos += 7.0
        }
    }

    @Test
    fun wordsThatStartTogetherUseTheLastAsTheNextAndEntryWord() {
        val words =
            listOf(
                tword("a", 1000, 1500, 0),
                tword("b", 1500, 2000, 1),
                tword("c", 1500, 2000, 2),
                tword("d", 2500, 3000, 3),
            )
        val plan = planOf(phrase(0, 1000, 3000, words))
        val interp = TimelineInterpolator(plan.phrases)
        // From a the ring glides straight to c (the last of the tied pair), not b.
        val early = interp.sample(1200.0)
        assertEquals(0, early.activeWordIndex)
        assertEquals(2, early.nextWordIndex)
        assertTrue(early.wordGlideFraction > 0f && early.wordGlideFraction < 1f)
        // At the tie the active word is c.
        val tie = interp.sample(1500.0)
        assertEquals(2, tie.activeWordIndex)
        assertEquals(0f, tie.wordGlideFraction)
        assertEquals(3, tie.nextWordIndex)
        // Glide from c to d is over c's start 1500 to d's start 2500.
        assertEquals(0.5f, interp.sample(2000.0).wordGlideFraction, 1e-6f)
    }

    @Test
    fun aPhraseWhoseFirstWordsStartTogetherEntersOnTheLastOfThem() {
        val words =
            listOf(
                tword("a", 2000, 2400, 0),
                tword("b", 2000, 2400, 1),
                tword("c", 3000, 4000, 2),
            )
        val next = phrase(1, 5000, 6000, listOf(tword("x", 5000, 6000, 0)))
        val plan = planOf(phrase(0, 2000, 4000, words), next)
        val interp = TimelineInterpolator(plan.phrases)
        val lead = interp.sample(1000.0)
        assertEquals(1, lead.activeWordIndex)
        assertEquals(1, lead.entryWordIndex)
        assertEquals(2, lead.nextWordIndex)
        val atStart = interp.sample(2000.0)
        assertEquals(1, atStart.activeWordIndex)
        assertEquals(0f, atStart.wordGlideFraction)
        assertEquals(2, atStart.nextWordIndex)
        val connector = interp.sample(4000.0)
        assertEquals(0, connector.entryWordIndex)
        assertEquals(0, connector.activePhraseIndex)
        // On the first phrase the entry word is the next phrase's entry word.
        val before = interp.sample(3990.0)
        assertEquals(0, before.entryWordIndex)
    }

    @Test
    fun zeroLengthWordsStayFiniteAndContinuous() {
        val words =
            listOf(
                tword("a", 1000, 1000, 0),
                tword("b", 1500, 2500, 1),
                tword("c", 2500, 2500, 2),
            )
        val plan = planOf(phrase(0, 1000, 2500, words), lyric(1, 3000, 5000))
        val interp = TimelineInterpolator(plan.phrases)
        var previousRail = 0f
        var pos = 0.0
        while (pos <= 5000.0) {
            val s = interp.sample(pos)
            assertFiniteInRange(s, "zero-length at $pos")
            if (s.activePhraseIndex == 0 && !s.isLeadInBeforeStart) {
                assertTrue(s.phraseRailFraction >= previousRail - 1e-6f, "rail went back at $pos")
                previousRail = s.phraseRailFraction
            }
            if (s.activePhraseIndex == 1) previousRail = 0f
            pos += 1.0
        }
        val atZero = interp.sample(1000.0)
        assertEquals(0, atZero.activeWordIndex)
        assertEquals(1f, atZero.activeWordFraction)
        assertEquals(0f, atZero.wordGlideFraction)
    }

    @Test
    fun instrumentalPhrasesMoveThroughTheirDots() {
        val plan = planOf(lyric(0, 0, 1000), instrumental(1, 2000, 8000), lyric(2, 9000, 10_000))
        val interp = TimelineInterpolator(plan.phrases)
        val atStart = interp.sample(2000.0)
        assertEquals(1, atStart.activePhraseIndex)
        assertEquals(0, atStart.activeWordIndex)
        val atMiddle = interp.sample(5000.0)
        assertEquals(1, atMiddle.activePhraseIndex)
        assertEquals(1, atMiddle.activeWordIndex)
        val atLast = interp.sample(7000.0)
        assertEquals(2, atLast.activeWordIndex)
        var pos = 2000.0
        while (pos <= 8000.0) {
            assertFiniteInRange(interp.sample(pos), "instrumental $pos")
            pos += 13.0
        }
        assertEquals(0f, interp.sample(7000.0).connectorFraction) // still on the phrase, not yet travelling
    }

    @Test
    fun oneWordPhrasesAndTheLastPhraseAreHandled() {
        val plan = planOf(lyric(0, 0, 400, wordCount = 1), lyric(1, 400, 440, wordCount = 1), lyric(2, 4000, 5000, wordCount = 1))
        val interp = TimelineInterpolator(plan.phrases)
        var pos = 0.0
        while (pos <= 5000.0) {
            val s = interp.sample(pos)
            assertFiniteInRange(s, "one-word at $pos")
            pos += 1.0
        }
        // After the last phrase ends the ring stays on its only word with no connector.
        val after = interp.sample(9000.0)
        assertEquals(2, after.activePhraseIndex)
        assertEquals(0, after.activeWordIndex)
        assertEquals(0f, after.connectorFraction)
        assertEquals(1f, after.phraseRailFraction)
        val pose =
            TimelineCamera.ringPose(
                TimelineWorldLayout.build(plan, widthsOf(plan), PhoneMetrics),
                after,
            )
        assertEquals(0.0, pose.curveT, 1e-9)
    }

    @Test
    fun aLongGapIsRestUntilShortlyBeforeTheNextPhrase() {
        val plan = planOf(lyric(0, 0, 1000, wordCount = 1), lyric(1, 121_000, 122_000, wordCount = 1))
        val interp = TimelineInterpolator(plan.phrases)
        val afterPhrase = interp.sample(2000.0)
        assertEquals(0, afterPhrase.activePhraseIndex)
        assertEquals(0f, afterPhrase.connectorFraction)
        assertEquals(1f, afterPhrase.phraseRailFraction)
        // It stays exactly still for almost the whole gap.
        assertEquals(afterPhrase.connectorFraction, interp.sample(60_000.0).connectorFraction)
        assertEquals(afterPhrase.phraseRailFraction, interp.sample(60_000.0).phraseRailFraction)
        val nearNext = interp.sample(120_800.0)
        assertTrue(nearNext.activePhraseIndex == 0 && nearNext.connectorFraction > 0f && nearNext.connectorFraction < 1f)
        val rightBefore = interp.sample(120_999.0)
        assertTrue(rightBefore.connectorFraction > nearNext.connectorFraction)
        assertTrue(rightBefore.connectorFraction <= 1f)
        // At the next phrase start the sample belongs to the new phrase, at its entry word.
        val atNext = interp.sample(121_000.0)
        assertEquals(1, atNext.activePhraseIndex)
        assertEquals(0f, atNext.connectorFraction)
    }

    @Test
    fun connectorFractionIsMonotonicAndReachesTheNextPhraseByItsStart() {
        val plan = planOf(lyric(0, 0, 1000), lyric(1, 1000, 2500), lyric(2, 2501, 4000), lyric(3, 4000, 6000))
        val interp = TimelineInterpolator(plan.phrases)
        var previous = interp.sample(0.0)
        var pos = 1.0
        while (pos <= 6000.0) {
            val s = interp.sample(pos)
            if (s.activePhraseIndex == previous.activePhraseIndex) {
                assertTrue(s.connectorFraction >= previous.connectorFraction - 1e-6f, "connector went back at $pos")
                assertTrue(s.phraseRailFraction >= previous.phraseRailFraction - 1e-6f, "rail went back at $pos")
                assertTrue(abs(s.connectorFraction - previous.connectorFraction) < 0.05f, "connector jumped at $pos")
            }
            previous = s
            pos += 1.0
        }
        val justBefore = interp.sample(999.0)
        assertTrue(justBefore.connectorFraction > 0.9f, "connector was ${justBefore.connectorFraction}")
        assertEquals(1, interp.sample(1000.0).activePhraseIndex)
        assertEquals(0f, interp.sample(1000.0).connectorFraction)
    }

    @Test
    fun gapsOfOneMillisecondAndOverlappingPhrasesNeverBreakTheSample() {
        val tinyGap = planOf(lyric(0, 0, 1000), lyric(1, 1001, 2000))
        val overlap = planOf(lyric(0, 0, 2000), lyric(1, 1000, 3000))
        for (phrases in listOf(tinyGap.phrases, overlap.phrases)) {
            val interp = TimelineInterpolator(phrases)
            var previous = interp.sample(0.0)
            var pos = 1.0
            while (pos <= 3000.0) {
                val s = interp.sample(pos)
                assertFiniteInRange(s, "pos $pos")
                if (s.activePhraseIndex == previous.activePhraseIndex && !s.isLeadInBeforeStart) {
                    assertTrue(s.connectorFraction >= previous.connectorFraction - 1e-6f, "connector went back at $pos")
                    assertTrue(s.phraseRailFraction >= previous.phraseRailFraction - 1e-6f, "rail went back at $pos")
                }
                previous = s
                pos += 1.0
            }
            val world = TimelineWorldLayout.build(TimelinePlan(phrases), widthsOf(TimelinePlan(phrases)), PhoneMetrics)
            var lastPoint: WorldPoint? = null
            pos = 0.0
            while (pos <= 3000.0) {
                val point = TimelineCamera.ringPose(world, interp.sample(pos)).point
                assertTrue(point.x.isFinite() && point.y.isFinite(), "point at $pos")
                lastPoint?.let { assertTrue(abs(point.x - it.x) < 40.0 && abs(point.y - it.y) < 40.0, "ring jumped at $pos") }
                lastPoint = point
                pos += 1.0
            }
        }
    }

    @Test
    fun veryShortAndZeroLengthLastWordsWithNoGapBehaveAlikeWithoutATeleport() {
        fun planWith(
            lastStart: Long,
            lastEnd: Long,
        ): TimelinePlan {
            val words = listOf(tword("a", 0, 1000, 0), tword("b", lastStart, lastEnd, 1))
            return planOf(phrase(0, 0, 2000, words), phrase(1, 2000, 3000, listOf(tword("x", 2000, 3000, 0))))
        }
        val short = planWith(1999, 2000)
        val zero = planWith(2000, 2000)
        val iShort = TimelineInterpolator(short.phrases)
        val iZero = TimelineInterpolator(zero.phrases)
        val wShort = TimelineWorldLayout.build(short, widthsOf(short), PhoneMetrics)
        val wZero = TimelineWorldLayout.build(zero, widthsOf(zero), PhoneMetrics)
        var previous: WorldPoint? = null
        var maxMove = 0.0
        var connectorAtHalf = 0f
        var pos = 0.0
        while (pos <= 2000.0) {
            val a = iShort.sample(pos)
            val b = iZero.sample(pos)
            assertFiniteInRange(a, "short $pos")
            assertFiniteInRange(b, "zero $pos")
            assertEquals(a.connectorFraction, b.connectorFraction, 1e-6f, "fractions differ at $pos")
            assertTrue(a.connectorFraction >= 0f && a.connectorFraction <= 1f)
            if (pos == 1000.0) connectorAtHalf = a.connectorFraction
            val p = TimelineCamera.ringPose(wShort, a).point
            previous?.let { maxMove = maxOf(maxMove, kotlin.math.hypot(p.x - it.x, p.y - it.y)) }
            previous = p
            pos += 1.0
        }
        assertEquals(0f, connectorAtHalf, 1e-6f)
        assertTrue(maxMove < 5.0, "a very short or zero last word teleported: max move $maxMove dp per ms")
    }

    @Test
    fun sampleIsAPureFunctionOfPositionSoSeekingIsPlaying() {
        val plan =
            planOf(
                lyric(0, 1000, 4000, wordCount = 4),
                instrumental(1, 4000, 8000),
                lyric(2, 8500, 12_000, wordCount = 3, rtl = true),
            )
        val interp = TimelineInterpolator(plan.phrases)
        val positions = ArrayList<Double>()
        var pos = 0.0
        while (pos <= 12_500.0) {
            positions += pos
            pos += 37.0
        }
        val forward = positions.map { interp.sample(it) }
        val backward = positions.reversed().map { interp.sample(it) }.reversed()
        assertEquals(forward, backward)
        val middle = positions.size / 2
        assertEquals(forward[middle], interp.sample(positions[middle]))
    }
}
