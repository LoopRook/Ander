/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: which shows are waiting, the two orders, the caught-up split and the order toggle. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeShowsOrderB
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YourShowsTest {
    private fun episode(
        id: String,
        showId: String,
        lengthMin: Int?,
        leftMin: Int? = null,
    ) = Episode(
        song = SongItem(id = id, title = "Episode $id", thumbnail = null, artists = emptyList(), album = null),
        showId = showId,
        lengthMs = lengthMin?.let { it * 60_000L },
        positionMs = if (lengthMin != null && leftMin != null) (lengthMin - leftMin) * 60_000L else null,
        lastPlayed = 1L,
    )

    private fun show(id: String) = PodcastItem(id = id, title = "Show $id", thumbnail = null)

    private fun state(
        shows: List<String>,
        new: List<Episode> = emptyList(),
        started: List<Episode> = emptyList(),
    ) = PodcastHomeState(
        carryOn = started,
        newEpisodes = if (new.isEmpty()) emptyList() else listOf(DayGroup(LocalDate(2026, 12, 10), new)),
        shows = shows.map { show(it) to null },
    )

    private fun ids(list: List<ShowStatus>) = list.map { it.show.id }

    @Test
    fun aShowIsWaitingForNewEpisodesOrAPartPlayedOne() {
        val s =
            state(
                shows = listOf("a", "b", "c"),
                new = listOf(episode("n1", "a", 30)),
                started = listOf(episode("p1", "b", 50, leftMin = 21)),
            )
        val statuses = showStatuses(s)
        assertEquals(listOf(true, true, false), statuses.map { it.waiting })
        assertEquals(1, statuses[0].newCount)
        assertEquals(30, statuses[0].minutes)
        assertEquals(0, statuses[1].newCount)
        assertEquals(21, statuses[1].minutes)
        assertTrue(statuses[1].partPlayed)
    }

    @Test
    fun aShowWithNewEpisodesCountsItsNewestEpisodesLengthNotTheOlderOnes() {
        // The groups are newest first, so the first episode seen for a show is its newest.
        val s =
            PodcastHomeState(
                newEpisodes =
                    listOf(
                        DayGroup(LocalDate(2026, 12, 11), listOf(episode("new", "a", 45))),
                        DayGroup(LocalDate(2026, 12, 9), listOf(episode("old", "a", 12))),
                    ),
                shows = listOf(show("a") to null),
            )
        val status = showStatuses(s).single()
        assertEquals(2, status.newCount)
        assertEquals(45, status.minutes)
    }

    @Test
    fun aShowWithNewAndPartPlayedCountsAsNewAndUsesTheNewLength() {
        val s =
            state(
                shows = listOf("a"),
                new = listOf(episode("n", "a", 40)),
                started = listOf(episode("p", "a", 90, leftMin = 5)),
            )
        val status = showStatuses(s).single()
        assertEquals(1, status.newCount)
        assertEquals(40, status.minutes)
    }

    @Test
    fun aPartPlayedShowWithAnUnknownLengthIsStillWaitingButHasNoMinutes() {
        val s = state(shows = listOf("a"), started = listOf(episode("p", "a", null)))
        val status = showStatuses(s).single()
        assertTrue(status.waiting)
        assertEquals(null, status.minutes)
    }

    @Test
    fun newFirstPutsMostNewFirstThenPartPlayedByTimeLeft() {
        val statuses =
            listOf(
                ShowStatus(show("p30"), 0, 30, true),
                ShowStatus(show("n1"), 1, 20, false),
                ShowStatus(show("p10"), 0, 10, true),
                ShowStatus(show("n3"), 3, 60, false),
                ShowStatus(show("done"), 0, null, false),
            )
        val split = splitShows(statuses, HomeShowsOrderB.NEW_FIRST)
        assertEquals(listOf("n3", "n1", "p10", "p30"), ids(split.waiting))
        assertEquals(listOf("done"), ids(split.caughtUp))
    }

    @Test
    fun timeLeftIsLeastFirstAndUsesTheNewestEpisodeLengthForNewShows() {
        val statuses =
            listOf(
                ShowStatus(show("p30"), 0, 30, true),
                ShowStatus(show("n1long"), 1, 60, false),
                ShowStatus(show("n5short"), 5, 8, false),
                ShowStatus(show("p21"), 0, 21, true),
            )
        val split = splitShows(statuses, HomeShowsOrderB.TIME_LEFT)
        assertEquals(listOf("n5short", "p21", "p30", "n1long"), ids(split.waiting))
    }

    @Test
    fun equalShowsKeepTheOrderTheyCameIn() {
        val statuses =
            listOf(
                ShowStatus(show("x"), 2, 30, false),
                ShowStatus(show("y"), 2, 30, false),
                ShowStatus(show("z"), 2, 30, false),
            )
        assertEquals(listOf("x", "y", "z"), ids(splitShows(statuses, HomeShowsOrderB.NEW_FIRST).waiting))
        assertEquals(listOf("x", "y", "z"), ids(splitShows(statuses, HomeShowsOrderB.TIME_LEFT).waiting))
    }

    @Test
    fun anUnknownTimeSortsAfterEveryKnownTimeInBothOrders() {
        val statuses =
            listOf(
                ShowStatus(show("unknown"), 0, null, true),
                ShowStatus(show("p5"), 0, 5, true),
            )
        assertEquals(listOf("p5", "unknown"), ids(splitShows(statuses, HomeShowsOrderB.NEW_FIRST).waiting))
        assertEquals(listOf("p5", "unknown"), ids(splitShows(statuses, HomeShowsOrderB.TIME_LEFT).waiting))
    }

    @Test
    fun caughtUpShowsAreNeverWaitingAndKeepTheirOrderInBothOrders() {
        val statuses =
            listOf(
                ShowStatus(show("c1"), 0, null, false),
                ShowStatus(show("n"), 1, 5, false),
                ShowStatus(show("c2"), 0, null, false),
            )
        for (order in HomeShowsOrderB.entries) {
            val split = splitShows(statuses, order)
            assertEquals(listOf("n"), ids(split.waiting))
            assertEquals(listOf("c1", "c2"), ids(split.caughtUp))
        }
    }

    @Test
    fun oneNineteenAndFortyShowsAllSplitWithoutLosingAny() {
        for (count in listOf(0, 1, 19, 40)) {
            val statuses =
                List(count) { i ->
                    when (i % 3) {
                        0 -> ShowStatus(show("s$i"), i % 4 + 1, 10 + i, false)
                        1 -> ShowStatus(show("s$i"), 0, 5 + i, true)
                        else -> ShowStatus(show("s$i"), 0, null, false)
                    }
                }
            for (order in HomeShowsOrderB.entries) {
                val split = splitShows(statuses, order)
                assertEquals(count, split.waiting.size + split.caughtUp.size)
                assertEquals(count, (split.waiting + split.caughtUp).map { it.show.id }.toSet().size)
                assertTrue(split.waiting.all { it.waiting })
                assertTrue(split.caughtUp.none { it.waiting })
            }
        }
    }

    @Test
    fun theOrderButtonTogglesBackAndForth() {
        assertEquals(HomeShowsOrderB.TIME_LEFT, nextShowsOrder(HomeShowsOrderB.NEW_FIRST))
        assertEquals(HomeShowsOrderB.NEW_FIRST, nextShowsOrder(HomeShowsOrderB.TIME_LEFT))
        assertEquals(HomeShowsOrderB.NEW_FIRST, nextShowsOrder(nextShowsOrder(HomeShowsOrderB.NEW_FIRST)))
    }

    @Test
    fun chipsFlowLeftToRightAndWrapWhenALineIsFull() {
        assertEquals(0, chipRowCount(emptyList(), 300f, 8f))
        assertEquals(1, chipRowCount(listOf(100f, 100f, 80f), 300f, 8f))
        // 100 + 8 + 100 + 8 + 100 = 316 does not fit in 300.
        assertEquals(2, chipRowCount(listOf(100f, 100f, 100f), 300f, 8f))
        // A chip wider than the line takes a row of its own and does not stretch it.
        assertEquals(3, chipRowCount(listOf(50f, 900f, 50f), 300f, 8f))
    }
}
