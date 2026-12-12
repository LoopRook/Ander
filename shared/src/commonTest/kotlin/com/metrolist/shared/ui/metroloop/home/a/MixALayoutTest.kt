/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the slot tables, the shrink, the order rule and the moving rule of style A's Your Mix.
 */

package com.metrolist.shared.ui.metroloop.home.a

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MixALayoutTest {
    private fun near(
        expected: Float,
        actual: Float,
        eps: Float = 0.01f,
    ) = assertTrue(abs(expected - actual) <= eps, "expected $expected but was $actual")

    @Test
    fun openSlotsAtProgressZero() {
        val s = mixASlots(0f)
        assertEquals(5, s.size)
        assertEquals(listOf(78f, 232f, 236f), listOf(s[0].x, s[0].y, s[0].size))
        assertEquals(listOf(12f, 268f, 92f), listOf(s[1].x, s[1].y, s[1].size))
        assertEquals(listOf(286f, 214f, 92f), listOf(s[2].x, s[2].y, s[2].size))
        assertEquals(listOf(12f, 420f, 102f), listOf(s[3].x, s[3].y, s[3].size))
        assertEquals(listOf(284f, 420f, 96f), listOf(s[4].x, s[4].y, s[4].size))
    }

    @Test
    fun shrunkSlotsAtProgressOne() {
        val s = mixASlots(1f)
        assertEquals(listOf(190f, 100f, 178f), listOf(s[0].x, s[0].y, s[0].size))
        assertEquals(listOf(172f, 246f, 74f), listOf(s[1].x, s[1].y, s[1].size))
        assertEquals(listOf(332f, 118f, 54f), listOf(s[2].x, s[2].y, s[2].size))
        assertEquals(listOf(254f, 268f, 62f), listOf(s[3].x, s[3].y, s[3].size))
        assertEquals(listOf(322f, 246f, 64f), listOf(s[4].x, s[4].y, s[4].size))
    }

    @Test
    fun shapesBelongToTheSlot() {
        assertEquals(
            listOf(MixShapeKind.COOKIE, MixShapeKind.CIRCLE, MixShapeKind.FLOWER, MixShapeKind.FLOWER, MixShapeKind.CIRCLE),
            mixASlots(0.3f).map { it.shape },
        )
    }

    @Test
    fun halfWayIsTheSmoothstepNotTheMiddleOfTheScroll() {
        // Scroll 120.5 of 241 is half the way, and smoothstep(.5) is .5; scroll 60.25 is a quarter: smoothstep(.25) = .15625.
        near(0.5f, shrinkProgress(120.5f))
        near(0.15625f, shrinkProgress(60.25f))
        near(0f, shrinkProgress(-20f))
        near(1f, shrinkProgress(900f))
        val half = mixASlots(shrinkProgress(120.5f))[0]
        near(134f, half.x)
        near(166f, half.y)
        near(207f, half.size)
    }

    @Test
    fun theMeasuredLeaderAt120Scroll() {
        // Measurements: at 120 scroll the leader is at (133.7, 166.4), 207.2.
        val lead = mixASlots(shrinkProgress(120f))[0]
        near(133.7f, lead.x, 0.2f)
        near(166.4f, lead.y, 0.2f)
        near(207.2f, lead.size, 0.2f)
    }

    @Test
    fun tappingAnOuterCoverMakesItLeadAndKeepsTheRestInOrder() {
        assertEquals(listOf(3, 0, 1, 2, 4), mixAOrder(listOf(0, 1, 2, 3, 4), 3))
        assertEquals(listOf(2, 3, 0, 1, 4), mixAOrder(listOf(3, 0, 1, 2, 4), 2))
    }

    @Test
    fun tappingTheLeaderSendsItToTheBack() {
        assertEquals(listOf(1, 2, 3, 4, 0), mixAOrder(listOf(0, 1, 2, 3, 4), 0))
    }

    @Test
    fun tappingAnUnknownCoverChangesNothing() {
        assertEquals(listOf(0, 1, 2), mixAOrder(listOf(0, 1, 2), 7))
    }

    @Test
    fun withNamesAreTheCoversAfterTheLeader() {
        val names = listOf("A", "B", "C", "D", "E")
        assertEquals(listOf("A", "B"), mixAWithNames(names, listOf(3, 0, 1, 2, 4)))
        assertEquals(listOf("B"), mixAWithNames(names.take(2), listOf(0, 1)))
        assertEquals(emptyList(), mixAWithNames(names.take(1), listOf(0)))
    }

    @Test
    fun slotsFollowShrinkWhileMoving() {
        // A cover tapped when the page is half shrunk starts where it was drawn and ends at its new slot at the SAME shrink.
        val progress = shrinkProgress(120.5f)
        val slots = mixASlots(progress)
        val drawn = slots[3]
        val target = slots[0]
        val residual = mixAResidual(drawn, target)
        assertEquals(drawn, mixAMoving(target, residual, 1f).copy(shape = drawn.shape))
        assertEquals(target, mixAMoving(target, residual, 0f))
        // The page keeps scrolling to fully shrunk while the cover is half way: the target is the shrunk one, not the open one.
        val later = mixASlots(1f)[0]
        val mid = mixAMoving(later, residual, 0.5f)
        near(later.x + residual.dx / 2f, mid.x)
        near(later.size + residual.dsize / 2f, mid.size)
        val open = mixASlots(0f)[0]
        assertTrue(abs(mid.x - open.x) > 20f, "a moving cover must not jump to the open layout")
        // And once it has arrived it sits exactly in the slot of the current shrink.
        assertEquals(later, mixAMoving(later, residual, 0f))
    }

    @Test
    fun noResidualMeansTheTargetItself() {
        val t = mixASlots(0.4f)[2]
        assertEquals(t, mixAMoving(t, MixAResidual.None, 1f))
    }
}

class MixAWhyFitTest {
    @Test
    fun theBlockIsAsTallAsMeasuredAtNormalSize() {
        // 26.6 + 1 + two lines of 21 + 5 + the numbers line 21 = 95.6, inside the measured 104.
        assertTrue(mixAWhyWorstHeight(1f) <= MIX_A_WHY_HEIGHT)
    }

    @Test
    fun aLongNameAtOnePointThreeTimesStaysInsideTheSlotAndClearOfThePlayButton() {
        // Names are cut to the line limits, so the worst height is a fixed number; it ends before the slot ends.
        assertTrue(MIX_A_WHY_TOP + mixAWhyWorstHeight(1.3f) <= HOME_A_MIX_HEIGHT)
        assertTrue(MIX_A_WHY_LEFT + MIX_A_WHY_WIDTH < MIX_A_PLAY_LEFT)
    }
}
