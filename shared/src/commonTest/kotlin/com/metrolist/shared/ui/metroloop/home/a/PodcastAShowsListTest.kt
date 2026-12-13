/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the quiet line list's heights in style A, and that the sideways row keeps its round 15 height. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PodcastAShowsListTest {
    private fun statuses(
        waiting: Int,
        caught: Int,
    ) = List(waiting) { ShowStatus(PodcastItem("w$it", "Waiting $it", null), 1, 20, false) } +
        List(caught) { ShowStatus(PodcastItem("c$it", "Caught $it", null), 0, null, false) }

    @Test
    fun theSidewaysRowKeepsItsRound15Height() {
        assertEquals(PODCAST_A_ROW_TOP + PODCAST_A_SHOWS_ROW_HEIGHT, podcastAShowsHeight(statuses(3, 3), HomeShowsLookA.ROW), 0.01f)
        assertEquals(247f, podcastAShowsHeight(statuses(0, 5), HomeShowsLookA.ROW), 0.01f)
    }

    @Test
    fun rowsAreEightyHighWithThreeBetween() {
        assertEquals(0f, podcastAListHeight(0))
        assertEquals(80f, podcastAListHeight(1))
        assertEquals(80f * 3 + 3f * 2, podcastAListHeight(3))
        assertEquals(80f * 19 + 3f * 18, podcastAListHeight(19))
    }

    @Test
    fun onlyWaitingShowsAreRowsAndNoCaughtUpMeansNoChipBlock() {
        assertEquals(PODCAST_A_ROW_TOP + podcastAListHeight(4), podcastAShowsHeight(statuses(4, 0), HomeShowsLookA.LIST), 0.01f)
        assertEquals(0f, podcastACaughtHeight(emptyList()))
    }

    @Test
    fun theCaughtUpBlockIsALabelAndWrappedChipsSixteenBelowTheRows() {
        val oneChip = podcastACaughtHeight(listOf("Show"))
        assertEquals(16f + 19.6f + 8f + 52f, oneChip, 0.01f)
        val many = podcastACaughtHeight(List(40) { "Caught $it" })
        assertTrue(many > oneChip)
        assertEquals(
            PODCAST_A_ROW_TOP + podcastAListHeight(2) + oneChip,
            podcastAShowsHeight(statuses(2, 1).dropLast(1) + ShowStatus(PodcastItem("c", "Show", null), 0, null, false), HomeShowsLookA.LIST),
            0.01f,
        )
    }

    @Test
    fun withNothingWaitingTheChipsSitDirectlyUnderTheHeading() {
        val chipsOnly = podcastAShowsHeight(statuses(0, 3), HomeShowsLookA.LIST)
        val names = List(3) { "Caught $it" }
        assertEquals(PODCAST_A_ROW_TOP + podcastACaughtHeight(names) - PODCAST_A_CAUGHT_TOP, chipsOnly, 0.01f)
    }

    @Test
    fun oneNineteenAndFortyShowsStayInTheirOrderOfSize() {
        val sizes = listOf(1, 19, 40).map { podcastAShowsHeight(statuses(it / 3, it - it / 3), HomeShowsLookA.LIST) }
        assertTrue(sizes[0] < sizes[1] && sizes[1] < sizes[2])
    }

    @Test
    fun theSectionHeightFollowsTheLook() {
        val list = statuses(5, 5)
        assertTrue(podcastAShowsHeight(list, HomeShowsLookA.LIST) > podcastAShowsHeight(list, HomeShowsLookA.ROW))
    }
}
