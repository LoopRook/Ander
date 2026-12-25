/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.layout

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MetroLoopSidewaysPlanTest {
    @Test
    fun onlyASidewaysPhoneWithRoomForTwoColumnsGetsTheDeck() {
        assertTrue(sidewaysTwoColumns(phoneSized = true, width = 891.dp, height = 411.dp))
        assertTrue(sidewaysTwoColumns(phoneSized = true, width = 600.dp, height = 320.dp))
        assertFalse(sidewaysTwoColumns(phoneSized = true, width = 891.dp, height = 319.dp), "short split screen")
        assertFalse(sidewaysTwoColumns(phoneSized = true, width = 440.dp, height = 411.dp), "half of a sideways phone")
        assertFalse(sidewaysTwoColumns(phoneSized = true, width = 411.dp, height = 891.dp), "upright")
        assertFalse(sidewaysTwoColumns(phoneSized = false, width = 1280.dp, height = 800.dp), "tablet")
    }

    @Test
    fun thereIsOneHeartAndOneMenuWhereverTheHeartIsPut() {
        for (like in SidewaysLikeSpot.entries) {
            for (lyrics in listOf(false, true)) {
                for (guest in listOf(false, true)) {
                    val row = planSidewaysRow(guest, castAvailable = true, like = like)
                    val title = planSidewaysTitleActions(lyrics, canExpandLyrics = true, like = like)
                    assertEquals(1, row.count { it == MetroLoopRowAction.LIKE } + title.count { it == MetroLoopTitleAction.LIKE })
                    assertEquals(MetroLoopRowAction.MENU, row.last())
                    assertFalse(MetroLoopTitleAction.PLAYER_MENU in title)
                }
            }
        }
    }

    @Test
    fun castShowsOnlyWhenItCanBeUsed() {
        assertTrue(MetroLoopRowAction.CAST in planSidewaysRow(isListenTogetherGuest = false, castAvailable = true))
        assertFalse(MetroLoopRowAction.CAST in planSidewaysRow(isListenTogetherGuest = false, castAvailable = false))
        assertFalse(MetroLoopRowAction.CAST in planSidewaysRow(isListenTogetherGuest = true, castAvailable = true))
    }

    @Test
    fun theLyricsButtonsShowOnlyWithTheLyrics() {
        assertEquals(listOf(MetroLoopTitleAction.LIKE), planSidewaysTitleActions(false, true, SidewaysLikeSpot.TITLE_ROW))
        assertEquals(
            listOf(MetroLoopTitleAction.LYRICS_MENU, MetroLoopTitleAction.LIKE),
            planSidewaysTitleActions(true, false, SidewaysLikeSpot.TITLE_ROW),
        )
    }

    @Test
    fun bothButtonRowsFitEveryPane() {
        // 224 dp is the deck of the smallest two-column window (600 dp) with a 40 dp cutout; 389 dp that of an 891 dp phone.
        for (pane in 224..500 step 4) {
            for (height in listOf(256, 319, 320, 411)) {
                for (actions in 4..6) {
                    val sizes = sidewaysDeckSizes(pane.dp, height.dp, actions)
                    val controls = sizes.play + sizes.skip * 2 + sizes.mode * 2
                    val row = sizes.action * actions + sizes.actionGap * (actions - 1)
                    assertTrue(controls <= pane.dp + 0.1.dp, "controls $controls in $pane")
                    assertTrue(row <= pane.dp + 0.1.dp, "$actions buttons $row in $pane")
                }
            }
        }
    }

    @Test
    fun theControlsStayInViewBesideTheOpenQueue() {
        // 304 dp is a 360 dp tall phone without its bars, 347 dp a 411 dp one.
        for (fontScale in listOf(1f, 1.3f, 2f)) {
            val density = Density(2.625f, fontScale)
            for (height in 304..400) {
                val sizes = sidewaysDeckSizes(360.dp, height.dp, 5)
                val cover = sidewaysQueueCover(360.dp, height.dp, sizes, density)
                val used = cover + 8.dp + sidewaysSeekBarHeight(density) + 4.dp + sizes.play + 12.dp + sizes.action + 8.dp
                assertTrue(used <= height.dp, "$used in $height at $fontScale")
            }
        }
        assertEquals(96.dp, sidewaysQueueCover(360.dp, 347.dp, sidewaysDeckSizes(360.dp, 347.dp, 5), Density(2.625f)))
    }

    @Test
    fun theSeekBarIsAsTallAsMeasuredOnAPhone() {
        // 169 px at 420 dpi, from the top of the seek bar to the bottom of the times.
        assertEquals(169f / 2.625f, sidewaysSeekBarHeight(Density(2.625f)).value, 0.1f)
    }

    @Test
    fun theTitleKeepsRoomBesideTheOpenQueue() {
        for (pane in 224..360) {
            val sizes = sidewaysDeckSizes(pane.dp, 347.dp, 5)
            val cover = sidewaysQueueCover(pane.dp, 347.dp, sizes, Density(2.625f))
            val title = pane.dp - cover - 12.dp - 12.dp - sizes.title
            assertTrue(title >= 88.dp, "$title in $pane")
        }
    }

    @Test
    fun aRoomyPaneKeepsTheUprightSizes() {
        val sizes = sidewaysDeckSizes(389.dp, 387.dp, 5)
        assertEquals(56.dp, sizes.skip)
        assertEquals(52.dp, sizes.mode)
        assertEquals(52.dp, sizes.action)
    }

    // T147: the bigger deck of the full sideways player
    private val phone = Density(2.75f)

    @Test
    fun aPhoneOnADeskGetsTheBiggerDeckAndTheNextLine() {
        // 850.9 x 392.7 dp, a 37 dp cutout, a 24 dp navigation bar and no status bar.
        val sizes = sidewaysFullDeckSizes(351.dp, 368.7.dp, 5, phone, showsNext = true)
        assertTrue(sizes.large)
        assertEquals(88.dp, sizes.play)
        assertEquals(68f, sizes.skip.value, 0.1f)
        assertEquals(60f, sizes.mode.value, 0.1f)
        assertEquals(57.4f, sizes.action.value, 0.1f)
        assertEquals(40.dp, sizes.next)
    }

    @Test
    fun aSmallPhoneOrAShortWindowKeepsTheHandSizes() {
        val hand = sidewaysDeckSizes(351.dp, 300.dp, 5)
        assertEquals(hand, sidewaysFullDeckSizes(351.dp, 300.dp, 5, phone, showsNext = true).copy(next = 0.dp))
        assertFalse(sidewaysFullDeckSizes(300.dp, 400.dp, 5, phone, showsNext = true).large, "a narrow pane")
        assertFalse(sidewaysFullDeckSizes(351.dp, 368.7.dp, 5, Density(2.75f, 2f), showsNext = true).large, "the largest font size")
    }

    // By the plan's own count; SidewaysDeckPiecesTest holds the real pieces against that count.
    @Test
    fun theBiggerDeckAndTheNextLineStayWithinTheCountedHeight() {
        for (fontScale in listOf(1f, 1.15f, 1.3f, 1.5f, 2f)) {
            val density = Density(2.75f, fontScale)
            for (pane in 224..480 step 8) {
                for (height in 256..590) {
                    for (actions in 4..5) {
                        val sizes = sidewaysFullDeckSizes(pane.dp, height.dp, actions, density, showsNext = true)
                        val used = sidewaysDeckHeight(sizes, height.dp, density) + sizes.next
                        val at = "$pane x $height at $fontScale"
                        if (sizes.large || sizes.next > 0.dp) assertTrue(used <= height.dp + 0.01.dp, "$used in $at")
                        assertTrue(sizes.play + sizes.skip * 2 + sizes.mode * 2 <= pane.dp + 0.1.dp, at)
                        assertTrue(sizes.action * actions + sizes.actionGap * (actions - 1) <= pane.dp + 0.1.dp, at)
                    }
                }
            }
        }
    }

    @Test
    fun theNextLineTakesOnlyRoomThatIsLeft() {
        val with = sidewaysFullDeckSizes(351.dp, 368.7.dp, 5, phone, showsNext = true)
        assertEquals(with.copy(next = 0.dp), sidewaysFullDeckSizes(351.dp, 368.7.dp, 5, phone, showsNext = false))
        val tight = sidewaysFullDeckSizes(351.dp, 340.dp, 5, phone, showsNext = true)
        assertTrue(tight.large)
        assertEquals(0.dp, tight.next)
    }
}
