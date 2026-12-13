/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the quiet line list's heights in style A at real phone widths and text sizes, and the round 15 row's height.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PodcastAShowsListTest {
    private val widths = listOf(320f, 360f, 392f)
    private val fonts = listOf(1.0f, 1.3f)

    private fun statuses(
        waiting: Int,
        caught: Int,
        name: String = "Show",
    ) = List(waiting) { ShowStatus(PodcastItem("w$it", name, null), 1, 20, false) } +
        List(caught) { ShowStatus(PodcastItem("c$it", name, null), 0, null, false) }

    private fun metrics(
        width: Float,
        font: Float,
    ) = ShowsMetrics(width / 392f, font)

    @Test
    fun theSidewaysRowKeepsItsRound15Height() {
        assertEquals(247f, podcastAShowsHeight(statuses(3, 3), HomeShowsLookA.ROW), 0.01f)
        assertEquals(247f, podcastAShowsHeight(statuses(0, 5), HomeShowsLookA.ROW), 0.01f)
    }

    @Test
    fun rowsAreEightyHighWithThreeBetweenAtNormalSize() {
        assertEquals(0f, podcastAListHeight(0))
        assertEquals(80f, podcastAListHeight(1))
        assertEquals(80f * 3 + 3f * 2, podcastAListHeight(3))
        assertEquals(80f * 19 + 3f * 18, podcastAListHeight(19))
    }

    @Test
    fun onlyWaitingShowsAreRowsAndNoCaughtUpMeansNoChipBlock() {
        assertEquals(42.8f + 4 * 80f + 3 * 3f, podcastAShowsHeight(statuses(4, 0), HomeShowsLookA.LIST), 0.01f)
        assertEquals(0f, podcastACaughtHeight(0))
    }

    @Test
    fun theCaughtUpBlockIsALabelAndATwoColumnGridSixteenBelowTheRows() {
        // 16 gap + 19.6 label + 8 + chip rows of 52 with 8 between.
        assertEquals(16f + 19.6f + 8f + 52f, podcastACaughtHeight(1), 0.01f)
        assertEquals(16f + 19.6f + 8f + 52f, podcastACaughtHeight(2), 0.01f)
        assertEquals(16f + 19.6f + 8f + 2 * 52f + 8f, podcastACaughtHeight(3), 0.01f)
        assertEquals(16f + 19.6f + 8f + 20 * 52f + 19 * 8f, podcastACaughtHeight(40), 0.01f)
        assertEquals(42.8f + 2 * 80f + 3f + 16f + 19.6f + 8f + 52f, podcastAShowsHeight(statuses(2, 1), HomeShowsLookA.LIST), 0.01f)
    }

    @Test
    fun withNothingWaitingTheChipsSitDirectlyUnderTheHeading() {
        assertEquals(42.8f + 19.6f + 8f + 2 * 52f + 8f, podcastAShowsHeight(statuses(0, 3), HomeShowsLookA.LIST), 0.01f)
    }

    @Test
    fun aRowGrowsWithTheTextSizeAndNeverGoesUnder48Dp() {
        // 320 wide, text 1.3: two lines of 22 and 15 sp need about 89 units, more than the 80 the mockup draws.
        val big = podcastAListRowHeight(metrics(320f, 1.3f))
        assertTrue(big > 80f)
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(podcastAListRowHeight(m) * m.scale >= 48f - 0.01f, "row $w $f")
                assertTrue(podcastAChipHeight(m) * m.scale >= 48f - 0.01f, "chip $w $f")
            }
        }
        assertEquals(80f, podcastAListRowHeight(metrics(392f, 1f)), 0.01f)
        assertEquals(52f, podcastAChipHeight(metrics(392f, 1f)), 0.01f)
    }

    @Test
    fun twentyShowsKeepTheCaughtUpBlockInsideTheSlotAtEveryWidthAndTextSize() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                val list = statuses(14, 6)
                val whole = podcastAShowsHeight(list, HomeShowsLookA.LIST, m)
                assertEquals(
                    42.8f + podcastAListHeight(14, m) + podcastACaughtHeight(6, m),
                    whole,
                    0.01f,
                    "$w $f",
                )
            }
        }
    }

    @Test
    fun namesNeverChangeTheHeight() {
        for (name in listOf("A", "A very long show name that cannot fit a chip at all", "非常に長い番組の名前がここに入ります")) {
            for (w in widths) {
                for (f in fonts) {
                    val m = metrics(w, f)
                    assertEquals(
                        podcastAShowsHeight(statuses(3, 5), HomeShowsLookA.LIST, m),
                        podcastAShowsHeight(statuses(3, 5, name), HomeShowsLookA.LIST, m),
                    )
                }
            }
        }
    }

    @Test
    fun oneNineteenAndFortyShowsGrowInOrder() {
        val sizes = listOf(1, 19, 40).map { podcastAShowsHeight(statuses(it / 3, it - it / 3), HomeShowsLookA.LIST) }
        assertTrue(sizes[0] < sizes[1] && sizes[1] < sizes[2])
    }
}
