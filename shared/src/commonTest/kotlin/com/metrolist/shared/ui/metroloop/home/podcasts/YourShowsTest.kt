/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: which shows are waiting, the day groups and their cap of three, the "New episodes count for" window, the counts,
 * both orders, the merged chip grid and the order toggle. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.metroloop.home.b.DayWord
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YourShowsTest {
    private val today = LocalDate(2026, 12, 12)

    private fun day(ago: Int): LocalDate = LocalDate.fromEpochDays(today.toEpochDays() + (-ago))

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
        news: List<Pair<Int, List<Episode>>> = emptyList(),
        started: List<Episode> = emptyList(),
    ) = PodcastHomeState(
        carryOn = started,
        newEpisodes = news.map { (ago, episodes) -> DayGroup(day(ago), episodes) },
        shows = shows.map { show(it) to null },
    )

    private fun status(
        id: String,
        news: Int = 0,
        minutes: Int? = null,
        part: Boolean = false,
        ago: Int? = null,
    ) = ShowStatus(show(id), news, minutes, part, newestDay = ago?.let { day(it) })

    private fun ids(list: List<ShowStatus>) = list.map { it.show.id }

    private fun chipIds(model: YourShowsModel) = model.chips.map { it.status.show.id }

    // ---- what waits in a show ----

    @Test
    fun aShowIsWaitingForNewEpisodesOrAPartPlayedOne() {
        val s =
            state(
                shows = listOf("a", "b", "c"),
                news = listOf(1 to listOf(episode("n1", "a", 30))),
                started = listOf(episode("p1", "b", 50, leftMin = 21)),
            )
        val statuses = showStatuses(s)
        assertEquals(listOf(true, true, false), statuses.map { it.waiting })
        assertEquals(1, statuses[0].newCount)
        assertEquals(30, statuses[0].minutes)
        assertEquals(day(1), statuses[0].newestDay)
        assertEquals(0, statuses[1].newCount)
        assertEquals(21, statuses[1].minutes)
        assertTrue(statuses[1].partPlayed)
    }

    @Test
    fun theNewCountIsAllTheShowsNewEpisodesAndItsRowSitsOnTheNewestOnesDay() {
        val s =
            state(
                shows = listOf("a"),
                news =
                    listOf(
                        1 to listOf(episode("new", "a", 45)),
                        3 to listOf(episode("old", "a", 12), episode("older", "a", 20)),
                    ),
            )
        val status = showStatuses(s).single()
        assertEquals(3, status.newCount)
        assertEquals(45, status.minutes)
        assertEquals(day(1), status.newestDay)
        assertEquals("new", status.newest?.song?.id)
        assertEquals("new", status.playEpisode?.song?.id)
    }

    @Test
    fun theWindowSettingDecidesWhichDaysCount() {
        val s =
            state(
                shows = listOf("a", "b"),
                news =
                    listOf(
                        2 to listOf(episode("a2", "a", 30)),
                        6 to listOf(episode("a6", "a", 30), episode("b6", "b", 30)),
                        20 to listOf(episode("a20", "a", 30)),
                    ),
            )

        fun counts(window: Int) = showStatuses(s, window, today).map { it.newCount }
        assertEquals(listOf(1, 0), counts(3))
        assertEquals(listOf(2, 1), counts(7))
        assertEquals(listOf(2, 1), counts(14))
        assertEquals(listOf(3, 1), counts(30))
    }

    @Test
    fun changingTheWindowNeedsNoNewPublishBecauseThePoolHoldsThirtyDays() {
        // Published at 7 days: the state's own list holds only the 2 day old episode, the pool holds both.
        val recent = DayGroup(day(2), listOf(episode("a2", "a", 30)))
        val older = DayGroup(day(20), listOf(episode("a20", "a", 30)))
        val s = PodcastHomeState(newEpisodes = listOf(recent), newsPool = listOf(recent, older), shows = listOf(show("a") to null))
        assertEquals(1, showStatuses(s, 7, today).single().newCount)
        assertEquals(2, showStatuses(s, 30, today).single().newCount)
        assertEquals(1, showStatuses(s, 14, today).single().newCount)
        // Narrowing works the same way, from the pool.
        assertEquals(0, showStatuses(s, 2, today).single().newCount)
    }

    @Test
    fun anUnreadableDayIsAgedByTheDayItWasFirstSeen() {
        val seen = DayGroup(null, listOf(episode("u", "a", 30)), seen = day(20))
        val s = PodcastHomeState(newsPool = listOf(seen), shows = listOf(show("a") to null))
        assertEquals(0, showStatuses(s, 7, today).single().newCount)
        assertEquals(1, showStatuses(s, 30, today).single().newCount)
        assertNull(showStatuses(s, 30, today).single().newestDay)
    }

    @Test
    fun anEpisodeExactlyAsOldAsTheWindowIsNotNew() {
        val s = state(shows = listOf("a"), news = listOf(7 to listOf(episode("e", "a", 30))))
        assertEquals(0, showStatuses(s, 7, today).single().newCount)
        assertEquals(1, showStatuses(s, 14, today).single().newCount)
    }

    @Test
    fun anEpisodeWhoseDayIsUnknownAlwaysCounts() {
        val s = PodcastHomeState(newEpisodes = listOf(DayGroup(null, listOf(episode("e", "a", 30)))), shows = listOf(show("a") to null))
        val status = showStatuses(s, 3, today).single()
        assertEquals(1, status.newCount)
        assertNull(status.newestDay)
    }

    @Test
    fun anEpisodeThatIsInCarryOnIsStartedSoItIsNotCountedAsNew() {
        val started = episode("same", "a", 40, leftMin = 10)
        val s = state(shows = listOf("a"), news = listOf(1 to listOf(started, episode("fresh", "a", 20))), started = listOf(started))
        val status = showStatuses(s).single()
        assertEquals(1, status.newCount)
        assertEquals("fresh", status.newest?.song?.id)
        assertTrue(status.partPlayed)
    }

    @Test
    fun aShowWithNewAndPartPlayedCountsAsNewAndUsesTheNewLength() {
        val s =
            state(
                shows = listOf("a"),
                news = listOf(1 to listOf(episode("n", "a", 40))),
                started = listOf(episode("p", "a", 90, leftMin = 5)),
            )
        val status = showStatuses(s).single()
        assertEquals(1, status.newCount)
        assertEquals(40, status.minutes)
        assertEquals("n", status.playEpisode?.song?.id)
    }

    @Test
    fun aPartPlayedShowPlaysItsPartPlayedEpisodeAndAnUnknownLengthHasNoMinutes() {
        val s = state(shows = listOf("a"), started = listOf(episode("p", "a", null)))
        val status = showStatuses(s).single()
        assertTrue(status.waiting)
        assertNull(status.minutes)
        assertEquals("p", status.playEpisode?.song?.id)
    }

    // ---- the model: day groups, the cap, the orders ----

    @Test
    fun showsWithNewEpisodesAreGroupedByTheDayOfTheirNewestOneNewestDayFirst() {
        val model =
            yourShowsModel(
                listOf(
                    status("old", news = 1, ago = 3),
                    status("today1", news = 1, ago = 0),
                    status("mid", news = 2, ago = 1),
                    status("today2", news = 4, ago = 0),
                ),
                HomeShowsOrderB.NEW_FIRST,
            )
        assertEquals(listOf(day(0), day(1), day(3)), model.groups.map { it.day })
        // Inside a day: most new episodes first, otherwise list order.
        assertEquals(listOf("today2", "today1"), ids(model.groups[0].shows))
        assertEquals(listOf("mid"), ids(model.groups[1].shows))
    }

    @Test
    fun atMostThreeDayGroupsAreMadeAndTheRestFallIntoTheChipsWithADot() {
        val model =
            yourShowsModel(
                listOf(
                    status("d0", news = 1, ago = 0),
                    status("d1", news = 1, ago = 1),
                    status("d2", news = 1, ago = 2),
                    status("d4", news = 2, ago = 4),
                    status("d5", news = 1, ago = 5),
                    status("plain"),
                ),
                HomeShowsOrderB.NEW_FIRST,
            )
        assertEquals(3, model.groups.size)
        assertEquals(listOf("d0", "d1", "d2"), model.groups.flatMap { ids(it.shows) })
        // The dotted chips come first, then the plain ones.
        assertEquals(listOf("d4", "d5", "plain"), chipIds(model))
        assertEquals(listOf(true, true, false), model.chips.map { it.newDot })
    }

    @Test
    fun aShowWithNoReadableDateTakesNoDaySlotAndIsADottedChip() {
        val model =
            yourShowsModel(
                listOf(
                    status("unknown", news = 3, ago = null),
                    status("a", news = 1, ago = 0),
                    status("b", news = 1, ago = 1),
                    status("c", news = 1, ago = 2),
                ),
                HomeShowsOrderB.NEW_FIRST,
            )
        // The three dated days all fit; the unknown one is not a day at all, only a dotted chip.
        assertEquals(listOf(day(0), day(1), day(2)), model.groups.map { it.day })
        assertEquals(listOf("unknown"), chipIds(model))
        assertTrue(model.chips.single().newDot)
        // Alone, it is still not a day: no rows, one dotted chip.
        val alone = yourShowsModel(listOf(status("unknown", news = 3)), HomeShowsOrderB.NEW_FIRST)
        assertTrue(alone.groups.isEmpty())
        assertEquals(listOf("unknown"), chipIds(alone))
        // A fourth dated day and an unknown one both become dotted chips: the later dated day first, then the unknown one.
        val many =
            yourShowsModel(
                listOf(
                    status("unknown", news = 3, ago = null),
                    status("a", news = 1, ago = 0),
                    status("b", news = 1, ago = 1),
                    status("c", news = 1, ago = 2),
                    status("d", news = 1, ago = 3),
                ),
                HomeShowsOrderB.NEW_FIRST,
            )
        assertEquals(listOf("d", "unknown"), chipIds(many))
        assertEquals(listOf(true, true), many.chips.map { it.newDot })
    }

    @Test
    fun newFirstPutsPartPlayedRowsAfterTheDayGroups() {
        val statuses =
            listOf(
                status("p30", minutes = 30, part = true),
                status("n1", news = 1, minutes = 20, ago = 1),
                status("p10", minutes = 10, part = true),
                status("pUnknown", part = true),
                status("done"),
            )
        val model = yourShowsModel(statuses, HomeShowsOrderB.NEW_FIRST)
        assertTrue(model.leading.isEmpty())
        assertEquals(listOf("n1"), model.groups.flatMap { ids(it.shows) })
        assertEquals(listOf("p10", "p30", "pUnknown"), ids(model.trailing))
        assertEquals(listOf("done"), chipIds(model))
    }

    @Test
    fun timeLeftPutsPartPlayedRowsFirstLeastTimeLeftFirstThenTheDayGroups() {
        val statuses =
            listOf(
                status("n1", news = 1, minutes = 20, ago = 0),
                status("p30", minutes = 30, part = true),
                status("p21", minutes = 21, part = true),
                status("done"),
            )
        val model = yourShowsModel(statuses, HomeShowsOrderB.TIME_LEFT)
        assertEquals(listOf("p21", "p30"), ids(model.leading))
        assertTrue(model.trailing.isEmpty())
        assertEquals(listOf("n1"), model.groups.flatMap { ids(it.shows) })
        assertEquals(listOf("done"), chipIds(model))
    }

    @Test
    fun aShowWithNewEpisodesIsADayRowEvenWhenItIsAlsoPartPlayed() {
        val model = yourShowsModel(listOf(status("both", news = 1, minutes = 40, part = true, ago = 0)), HomeShowsOrderB.NEW_FIRST)
        assertEquals(listOf("both"), model.groups.flatMap { ids(it.shows) })
        assertTrue(model.trailing.isEmpty() && model.chips.isEmpty())
    }

    @Test
    fun theMergedGridHoldsEveryOtherShowOnceDottedOnesFirstAndKeepsListOrder() {
        val statuses =
            listOf(
                status("plain1"),
                status("d0", news = 1, ago = 0),
                status("plain2"),
                status("d1", news = 1, ago = 1),
                status("d2", news = 1, ago = 2),
                status("late1", news = 1, ago = 6),
                status("part", minutes = 5, part = true),
                status("late2", news = 3, ago = 8),
                status("plain3"),
            )
        for (order in HomeShowsOrderB.entries) {
            val model = yourShowsModel(statuses, order)
            // The dotted chips come newest day first, then the plain ones as they came.
            assertEquals(listOf("late1", "late2", "plain1", "plain2", "plain3"), chipIds(model), order.name)
            assertEquals(listOf(true, true, false, false, false), model.chips.map { it.newDot })
            // Every show is drawn exactly once, as a row or a chip.
            val drawn = model.leading + model.groups.flatMap { it.shows } + model.trailing + model.chips.map { it.status }
            assertEquals(statuses.map { it.show.id }.sorted(), drawn.map { it.show.id }.sorted(), order.name)
        }
    }

    @Test
    fun anOddNumberOfChipsLeavesTheLastOneAloneAndFullWidth() {
        assertEquals(0, chipGridRows(0))
        assertEquals(1, chipGridRows(1))
        assertEquals(1, chipGridRows(2))
        assertEquals(2, chipGridRows(3))
        assertEquals(20, chipGridRows(40))
        val three = listOf("a", "b", "c")
        assertEquals(listOf("a", "b"), chipGridRow(three, 0))
        assertEquals(listOf("c"), chipGridRow(three, 1))
        assertEquals(emptyList(), chipGridRow(three, 2))
        // The widths the screens draw with (a chip's weight in its row): half each on a full row, the whole row for a lone chip.
        assertEquals(listOf(0.5f, 0.5f), chipGridCells(three, 0).map { it.share })
        assertEquals(listOf("c"), chipGridCells(three, 1).map { it.chip })
        assertEquals(listOf(1f), chipGridCells(three, 1).map { it.share })
        assertEquals(listOf(1f), chipGridCells(listOf("a"), 0).map { it.share })
        assertEquals(listOf(0.5f, 0.5f), chipGridCells(listOf("a", "b"), 0).map { it.share })
        // Every row of every count is filled edge to edge, and a lone chip appears exactly when the count is odd.
        for (count in 0..41) {
            val all = List(count) { "c$it" }
            val rows = (0 until chipGridRows(count)).map { chipGridCells(all, it) }
            assertEquals(all, rows.flatten().map { it.chip }, "count $count")
            rows.forEach { assertEquals(1f, it.sumOf { cell -> cell.share.toDouble() }.toFloat(), 0.0001f, "count $count") }
            assertEquals(count % 2, rows.count { it.size == 1 }, "count $count")
        }
    }

    @Test
    fun noShowsIsAnEmptyModelAndOneShowIsOneChip() {
        assertTrue(yourShowsModel(emptyList(), HomeShowsOrderB.NEW_FIRST).isEmpty)
        val one = yourShowsModel(listOf(status("x")), HomeShowsOrderB.NEW_FIRST)
        assertFalse(one.isEmpty)
        assertEquals(0, one.rowCount)
        assertEquals(listOf("x"), chipIds(one))
    }

    @Test
    fun theModelForThePageReadsTheWindowAndTheOrderFromTheInputs() {
        val s =
            state(
                shows = listOf("a", "b"),
                news = listOf(2 to listOf(episode("a2", "a", 30)), 10 to listOf(episode("b10", "b", 30))),
                started = listOf(episode("p", "c", 60, leftMin = 20)),
            )
        val wide = yourShowsModelFor(s, ShowsInputs(HomeShowsOrderB.NEW_FIRST, 14, today))
        assertEquals(listOf("a", "b"), wide.groups.flatMap { ids(it.shows) })
        val narrow = yourShowsModelFor(s, ShowsInputs(HomeShowsOrderB.NEW_FIRST, 3, today))
        assertEquals(listOf("a"), narrow.groups.flatMap { ids(it.shows) })
        assertEquals(listOf("b"), chipIds(narrow))
    }

    // ---- the sort button ----

    @Test
    fun theOrderButtonTogglesBackAndForthAndSaysWhereItGoes() {
        assertEquals(HomeShowsOrderB.TIME_LEFT, nextShowsOrder(HomeShowsOrderB.NEW_FIRST))
        assertEquals(HomeShowsOrderB.NEW_FIRST, nextShowsOrder(HomeShowsOrderB.TIME_LEFT))
        assertEquals(HomeShowsOrderB.NEW_FIRST, nextShowsOrder(nextShowsOrder(HomeShowsOrderB.NEW_FIRST)))
        assertEquals(ShowsSortLabel(HomeShowsOrderB.NEW_FIRST, HomeShowsOrderB.TIME_LEFT), showsSortLabel(HomeShowsOrderB.NEW_FIRST))
        assertEquals(ShowsSortLabel(HomeShowsOrderB.TIME_LEFT, HomeShowsOrderB.NEW_FIRST), showsSortLabel(HomeShowsOrderB.TIME_LEFT))
    }

    // ---- the day names ----

    @Test
    fun aDayIsNamedByWordThisWeekAndByDaysAgoAfterThat() {
        assertEquals(ShowsDayLabel.Word(DayWord.Today), showsDayLabel(today, today))
        assertEquals(ShowsDayLabel.Word(DayWord.Yesterday), showsDayLabel(day(1), today))
        assertEquals(ShowsDayLabel.Word(DayWord.Weekday(day(3).dayOfWeek)), showsDayLabel(day(3), today))
        assertEquals(
            ShowsDayLabel.Word(DayWord.Weekday(DayOfWeek.SATURDAY)),
            showsDayLabel(LocalDate(2026, 12, 5), LocalDate(2026, 12, 11)),
        )
        assertEquals(ShowsDayLabel.DaysAgo(7), showsDayLabel(day(7), today))
        assertEquals(ShowsDayLabel.DaysAgo(30), showsDayLabel(day(30), today))
        assertEquals(ShowsDayLabel.Unknown, showsDayLabel(null, today))
        // A clock set back is still today's news.
        assertEquals(ShowsDayLabel.Word(DayWord.Today), showsDayLabel(LocalDate.fromEpochDays(today.toEpochDays() + 2), today))
    }

    // ---- the units ----

    @Test
    fun metricsTurnDpIntoDesignUnitsKeepTapTargetsAt48DpAndScaleText() {
        val narrow = ShowsMetrics(scale = 320f / 392f, fontScale = 1.3f)
        assertEquals(48f / (320f / 392f), narrow.tap(10f), 0.01f)
        assertEquals(100f, narrow.tap(100f), 0.01f)
        assertEquals(10f, ShowsMetrics().units(10f), 0.001f)
        // Text follows the layout, down to 12.5 sp (T77, the mockups' smallest) and never below; a small design size is never raised.
        assertEquals(20f * 320f / 392f, narrow.sp(20f), 0.001f)
        assertEquals(12.5f, narrow.sp(14f), 0.001f)
        assertEquals(12.5f, narrow.sp(12.5f), 0.001f)
        assertEquals(12.5f, ShowsMetrics(0.5f, 1f).sp(14f), 0.001f)
        assertEquals(9f, ShowsMetrics(0.5f, 1f).sp(9f), 0.001f)
        assertEquals(14f, ShowsMetrics().sp(14f), 0.001f)
        // A line is the scaled text size times the line height times the phone's text size, as design units.
        val line = narrow.lineUnits(14f, 1.4f)
        assertEquals(narrow.sp(14f) * 1.4f * 1.3f / narrow.scale, line, 0.001f)
        assertTrue(ShowsMetrics(1f, 2f).lineUnits(14f, 1.4f) > ShowsMetrics(1f, 1f).lineUnits(14f, 1.4f) * 1.99f)
    }
}
