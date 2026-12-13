/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the slot tables, the shrink, the order rule and the moving rule of style A's Your Mix.
 */

package com.metrolist.shared.ui.metroloop.home.a

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
    private val gaps = MIX_A_WHY_LED_GAP + MIX_A_WHY_NUMBERS_GAP

    @Test
    fun theBlockMayGrowUpwardOnlyThirteenUnitsAboveItsMeasuredTop() {
        assertEquals(MIX_A_WHY_BOTTOM - (MIX_A_WHY_TOP - 13f), MIX_A_WHY_MAX_HEIGHT)
        // The lowest cover in any layout ends at 522 (cover 4 open: 420 + 102), so the block's top never goes above that.
        assertTrue(MIX_A_WHY_BOTTOM - MIX_A_WHY_MAX_HEIGHT > 522f)
    }

    @Test
    fun atNormalSizeBothLinesFitWithTheNumbersOnTwoLines() {
        // Led by 26.6, numbers on two lines 42, gaps 6: 74.6 of 117 leaves room for both one-mix lines.
        assertEquals(2, mixAOneMixLines(MIX_A_WHY_MAX_HEIGHT, 26.6f + gaps + 42f, 21f))
    }

    @Test
    fun atOnePointThreeTheOneMixLineGivesWayBeforeTheNumbers() {
        val s = 1.3f
        // Numbers wrapped to two lines: nothing is left for the one-mix line, and the numbers keep their two lines.
        val twoLines = mixAOneMixLines(MIX_A_WHY_MAX_HEIGHT, 26.6f * s + gaps + 2 * 21f * s, 21f * s)
        assertEquals(0, twoLines)
        assertTrue(26.6f * s + gaps + 2 * 21f * s <= MIX_A_WHY_MAX_HEIGHT, "the led line and the numbers alone must fit")
        // Numbers on one line: one line of the sentence fits.
        assertEquals(1, mixAOneMixLines(MIX_A_WHY_MAX_HEIGHT, 26.6f * s + gaps + 21f * s, 21f * s))
    }

    @Test
    fun theBlockNeverGrowsPastTheLimitWhateverTheNames() {
        // Names only change how many characters a line holds; the line count is capped, so the height is bounded by the fit.
        for (scale in listOf(1f, 1.15f, 1.3f)) {
            for (numberLines in 1..2) {
                val fixed = 26.6f * scale + gaps + numberLines * 21f * scale
                val lines = mixAOneMixLines(MIX_A_WHY_MAX_HEIGHT, fixed, 21f * scale)
                assertTrue(fixed + lines * 21f * scale <= MIX_A_WHY_MAX_HEIGHT, "scale $scale, $numberLines number lines")
            }
        }
    }

    @Test
    fun theTextClearsThePlayButton() {
        assertTrue(MIX_A_WHY_LEFT + MIX_A_WHY_WIDTH < MIX_A_PLAY_LEFT)
    }
}

class MixACoversTest {
    private val ids = (1..9).map { "a$it" }

    @Test
    fun theFirstFiveAreShownWhenTheMixLeaderIsAmongThem() {
        assertEquals(ids.take(5), mixACoverIds(ids, "a3"))
        assertEquals(ids.take(5), mixACoverIds(ids, null))
    }

    @Test
    fun aMixLeaderFromSixToNineTakesTheFirstPlace() {
        for (n in 6..9) {
            val covers = mixACoverIds(ids, "a$n")
            assertEquals(5, covers.size)
            assertEquals("a$n", covers.first())
            assertEquals(ids.take(4), covers.drop(1))
        }
    }

    @Test
    fun anUnknownMixLeaderChangesNothing() {
        assertEquals(ids.take(5), mixACoverIds(ids, "gone"))
    }

    @Test
    fun fewerThanFiveStayAsTheyAre() {
        assertEquals(listOf("a1", "a2"), mixACoverIds(listOf("a1", "a2"), "a2"))
    }

    @Test
    fun theNumbersWaitOnlyForACoverThatCanStillCome() {
        val covers = listOf("a7", "a1", "a2", "a3", "a4")
        // The mix is the shown leader's: numbers.
        assertEquals(30 to 12, mixANumbers("a7", covers, "a7", 30, 12, true))
        // The mix belongs to another shown cover: wait (getting ready).
        assertNull(mixANumbers("a1", covers, "a7", 30, 12, true))
        // No mix yet: wait.
        assertNull(mixANumbers("a1", covers, null, 0, 0, true))
        // The mix's leader is not a cover at all: use the mix as it is, never wait for it.
        assertEquals(30 to 12, mixANumbers("a1", covers, "a9", 30, 12, true))
        // A mix that is not settled yet (T65) is not ready, led by anyone, and for a leader outside the covers too.
        assertNull(mixANumbers("a7", covers, "a7", 30, 12, false))
        assertNull(mixANumbers("a1", covers, "a9", 30, 12, false))
    }
}

class MixAPinTest {
    @Test
    fun theCoversStandStillWhileTheyShrinkThenScrollAwayWithThePage() {
        // Mockup: covers and title are in the sticky block. Where a cover is on the screen = slot y + pin offset - scroll.
        fun screenY(scroll: Float) = mixASlots(shrinkProgress(scroll))[0].y + mixAPinOffset(scroll) - scroll
        // Open: at its open place. At 120: the measured (133.7, 166.4) leader y. At 241: the shrunk y. Then one for one.
        assertEquals(232f, screenY(0f))
        assertTrue(abs(166.4f - screenY(120f)) < 0.2f, "at 120 the leader is at y 166.4 on screen")
        assertTrue(abs(100f - screenY(241f)) < 0.01f)
        assertTrue(abs(screenY(300f) - (100f - 59f)) < 0.01f)
        assertTrue(abs(screenY(341f) - 0f) < 0.01f)
    }

    @Test
    fun theOffsetIsTheScrollUntilTheShrinkIsDoneThenHolds() {
        assertEquals(0f, mixAPinOffset(-30f))
        assertEquals(60f, mixAPinOffset(60f))
        assertEquals(241f, mixAPinOffset(241f))
        assertEquals(241f, mixAPinOffset(900f))
    }

    @Test
    fun noCoverEverGoesAboveTheTopRowWhileItIsPinned() {
        // The top row is 92 tall and pinned for the same 241. The highest cover edge on screen must stay at or under it.
        for (scroll in listOf(0f, 40f, 120f, 200f, 241f)) {
            val p = shrinkProgress(scroll)
            val top = mixASlots(p).minOf { it.y } + mixAPinOffset(scroll) - scroll
            assertTrue(top >= 92f - 0.01f || scroll >= 241f || top >= 100f - 0.01f, "scroll $scroll: top $top")
        }
    }

    @Test
    fun afterTheShrinkTheCoversLeaveAtTheTopRowsOwnPace() {
        // The top row moves up by (scroll - 241) from 241 on; so do the covers: the gap between them never changes.
        val gap241 = (mixASlots(1f).minOf { it.y }) - 92f
        for (scroll in listOf(300f, 400f, 600f)) {
            val cover = mixASlots(1f).minOf { it.y } + mixAPinOffset(scroll) - scroll
            val row = 92f + homeATopRowOffset(com.metrolist.shared.ui.metroloop.home.side.HomeSide.MUSIC, scroll, true)
            assertTrue(abs((cover - row) - gap241) < 0.01f)
        }
    }
}
