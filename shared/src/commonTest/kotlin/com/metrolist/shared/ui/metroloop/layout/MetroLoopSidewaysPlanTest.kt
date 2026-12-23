/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.layout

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
        for (height in 304..400) {
            val sizes = sidewaysDeckSizes(360.dp, height.dp, 5)
            val cover = sidewaysQueueCover(height.dp, sizes)
            val used = cover + 8.dp + 50.dp + 4.dp + sizes.play + 12.dp + sizes.action + 8.dp
            assertTrue(used <= height.dp, "$used in $height")
        }
        assertEquals(96.dp, sidewaysQueueCover(347.dp, sidewaysDeckSizes(360.dp, 347.dp, 5)))
    }

    @Test
    fun aRoomyPaneKeepsTheUprightSizes() {
        val sizes = sidewaysDeckSizes(389.dp, 387.dp, 5)
        assertEquals(56.dp, sizes.skip)
        assertEquals(52.dp, sizes.mode)
        assertEquals(52.dp, sizes.action)
    }
}
