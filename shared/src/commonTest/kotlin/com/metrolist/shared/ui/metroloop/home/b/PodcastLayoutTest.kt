/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T57: the podcast side's pure numbers: where each part goes, the dial's ticks, the depth of the time panels.
 * Names here are invented.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.ui.metroloop.home.podcasts.DayGroup
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.NewAccountStyle
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsInputs
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import com.metrolist.shared.ui.metroloop.home.podcasts.newAccountLayout
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastLayoutTest {
    private fun episode(id: String) =
        Episode(
            song =
                SongItem(
                    id = id,
                    title = "Episode $id",
                    thumbnail = null,
                    artists = listOf(ArtistTiny(null, "Invented Show")),
                    album = null,
                ),
            showId = "show",
            lengthMs = 40 * 60_000L,
            positionMs = 10 * 60_000L,
            lastPlayed = 1L,
        )

    private val day = LocalDate(2026, 12, 10)
    private val show = PodcastItem(id = "show", title = "Invented Show", thumbnail = null)

    private fun full(
        newRows: Int = 3,
        shows: Int = 4,
    ) = PodcastHomeState(
        carryOn = listOf(episode("a"), episode("b")),
        newEpisodes = listOf(DayGroup(day, List(newRows) { episode("n$it") })),
        shows = List(shows) { show.copy(id = "s$it") to null },
        saved = listOf(episode("s")),
        loaded = true,
    )

    @Test
    fun sectionsSitWhereTheMockupPutsThem() {
        val sections = podcastSections(full(), HomeTopButtons.WITH_NAMES)
        // T80: there is no New episodes part any more; Your shows follows How long straight away.
        assertEquals(listOf(PodcastPart.CARRY_ON, PodcastPart.TIME, PodcastPart.SHOWS), sections.map { it.part })
        assertEquals(0f, sections[0].top)
        assertEquals(684f, sections[0].height)
        // The heading of "How long have you got?" is at 714 (30 under its part's top), its scene at 760.
        assertEquals(684f, sections[1].top)
        assertEquals(714f, sections[1].top + PODCAST_TIME_HEADING_TOP)
        assertEquals(760f, sections[1].top + PODCAST_TIME_SCENE_TOP, 0.5f)
        // Your shows: heading 1198 (the time part ends at 1164), then the scenes from 1244. The four shows here have nothing
        // new, so the part is the one Library panel: 6 above it, the panel (two rows of chips), 32 below.
        assertEquals(1198f, sections[2].top + PODCAST_LIST_HEADING_TOP, 0.5f)
        assertEquals(1244f, sections[2].top + PODCAST_LIST_ROWS_TOP, 0.5f)
        // T77: nothing is new, so "Nothing new in 7 days." sits under the heading and pushes the scenes down by its block.
        // Panel: 12 + 17.5 + 4 + two chip rows of 48 with 8 between + 14 = 151.5; scene: 6 + 151.5 + 32 = 189.5.
        assertEquals(1244f + showsNoteBlock(ShowsMetrics()) + 189.5f, sections[2].top + sections[2].height, 0.01f)
    }

    @Test
    fun moreRowsMakeTheListsTaller() {
        // Three waiting shows (new episodes, all on one day) and five others: one day scene of 3 * 84 + 16 = 268, then ONE
        // Library scene: panel 12 + 17.5 + 4 + three chip rows of 48 with 8 between + 14 = 207.5, plus 6 above and 32 below = 245.5.
        val waiting = List(3) { episode("n$it").copy(showId = "s$it") }
        val state = full().copy(newEpisodes = listOf(DayGroup(day, waiting)), shows = List(8) { show.copy(id = "s$it") to null })
        val shows = podcastSections(state, HomeTopButtons.WITH_NAMES).last()
        assertEquals(PodcastPart.SHOWS, shows.part)
        assertEquals(80f + 268f + 245.5f, shows.height, 0.01f)
    }

    @Test
    fun popularFollowsYourShowsOrTakesTheirPlace() {
        val withShows = full().copy(suggested = listOf(show))
        assertEquals(
            listOf(PodcastPart.CARRY_ON, PodcastPart.TIME, PodcastPart.SHOWS, PodcastPart.POPULAR),
            podcastSections(withShows, HomeTopButtons.WITH_NAMES).map { it.part },
        )

        // T77: with no followed show the new account part draws the picks itself, so Popular is not drawn twice.
        val noShows = full().copy(shows = emptyList(), suggested = listOf(show))
        assertEquals(
            listOf(PodcastPart.CARRY_ON, PodcastPart.NEW_ACCOUNT, PodcastPart.TIME),
            podcastSections(noShows, HomeTopButtons.WITH_NAMES).map { it.part },
        )

        // The same slim rows as Your shows: 56 high with an 8 gap, in one scene 16 taller than its rows.
        fun popularHeight(cards: Int) =
            podcastSections(withShows.copy(suggested = List(cards) { show.copy(id = "p$it") }), HomeTopButtons.WITH_NAMES)
                .single { it.part == PodcastPart.POPULAR }
                .height
        assertEquals(PODCAST_LIST_ROWS_TOP + 2 * 64f + 16f, popularHeight(2))
        assertEquals(PODCAST_LIST_ROWS_TOP + 3 * 64f + 16f, popularHeight(3))
    }

    @Test
    fun howLongIsDrawnWithOnlySuggestions() {
        val state = PodcastHomeState(suggestedEpisodes = listOf(episode("s1")), loaded = true)
        assertEquals(
            listOf(PodcastPart.TITLE, PodcastPart.NEW_ACCOUNT, PodcastPart.TIME),
            podcastSections(state, HomeTopButtons.WITH_NAMES).map { it.part },
        )
        // The next longer choice is what the empty card offers; the longest offers none.
        assertEquals(TimeChoice.THIRTY, nextTimeChoice(TimeChoice.FIFTEEN))
        assertEquals(TimeChoice.HOUR_PLUS, nextTimeChoice(TimeChoice.THIRTY))
        assertNull(nextTimeChoice(TimeChoice.HOUR_PLUS))
    }

    @Test
    fun timePartIsHiddenWhenNoCandidateCanFit() {
        val unknown = episode("u").copy(lengthMs = null, positionMs = null)
        val finished = episode("f").copy(lengthMs = 40 * 60_000L, positionMs = 40 * 60_000L - 5_000L)
        val onlyUnknown =
            PodcastHomeState(
                carryOn = listOf(unknown),
                newEpisodes = listOf(DayGroup(day, listOf(unknown))),
                saved = listOf(unknown),
                loaded = true,
            )
        val onlyFinished =
            PodcastHomeState(
                carryOn = listOf(finished),
                newEpisodes = listOf(DayGroup(day, listOf(finished))),
                saved = listOf(finished),
                suggestedEpisodes = listOf(finished),
                loaded = true,
            )
        for (state in listOf(onlyUnknown, onlyFinished)) {
            assertTrue(podcastSections(state, HomeTopButtons.WITH_NAMES).none { it.part == PodcastPart.TIME })
            assertTrue(podcastSections(state, HomeTopButtons.ICONS_ONLY).none { it.part == PodcastPart.TIME })
        }
        assertTrue(podcastSections(full(), HomeTopButtons.WITH_NAMES).any { it.part == PodcastPart.TIME })
    }

    @Test
    fun aPageWithNoFollowedShowGetsTheNewAccountPartAndNoPlaceholder() {
        // T77: the old one-line placeholder is gone; "Find your first show" is a real part under the title.
        val sections = podcastSections(PodcastHomeState(loaded = true), HomeTopButtons.WITH_NAMES)
        assertEquals(listOf(PodcastPart.TITLE, PodcastPart.NEW_ACCOUNT), sections.map { it.part })
        assertTrue(podcastPartHasData(PodcastPart.NEW_ACCOUNT, PodcastHomeState(loaded = true)))
        // Not read yet (or the first read failed): nothing is known, so it is not a new account.
        assertFalse(podcastPartHasData(PodcastPart.NEW_ACCOUNT, PodcastHomeState()))
        // While the first refresh runs it waits, so it does not flash before the saved shows are read.
        assertFalse(podcastPartHasData(PodcastPart.NEW_ACCOUNT, PodcastHomeState(loading = true, loaded = true)))
        // One followed show and it is gone.
        assertFalse(podcastPartHasData(PodcastPart.NEW_ACCOUNT, PodcastHomeState(shows = listOf(show to null), loaded = true)))
    }

    @Test
    fun theNewAccountPartStartsUnderTheTitleAndEndsWhereItsLayoutSays() {
        val state = PodcastHomeState(suggested = List(4) { show.copy(id = "p$it") }, loaded = true)
        val part = podcastSections(state, HomeTopButtons.WITH_NAMES).single { it.part == PodcastPart.NEW_ACCOUNT }
        assertEquals(PODCAST_TITLE_CONTENT_TOP, part.top, 0.01f)
        assertEquals(newAccountLayout(ShowsMetrics(), NewAccountStyle.SLATE, 4).height, part.height, 0.01f)
        // No picks from YouTube Music: the part is just the headline panel, so it is shorter.
        val bare = podcastSections(PodcastHomeState(loaded = true), HomeTopButtons.WITH_NAMES).single { it.part == PodcastPart.NEW_ACCOUNT }
        assertTrue(bare.height < part.height)
    }

    @Test
    fun emptyPartsAreLeftOutAndTheRestClosesUp() {
        val noShows = podcastSections(full().copy(shows = emptyList()), HomeTopButtons.WITH_NAMES)
        assertEquals(listOf(PodcastPart.CARRY_ON, PodcastPart.NEW_ACCOUNT, PodcastPart.TIME), noShows.map { it.part })

        val noNews = podcastSections(full().copy(newEpisodes = emptyList()), HomeTopButtons.WITH_NAMES)
        assertEquals(listOf(PodcastPart.CARRY_ON, PodcastPart.TIME, PodcastPart.SHOWS), noNews.map { it.part })
        assertEquals(1164f, noNews[2].top)

        // T77: a show-less, news-less, history-less phone is a new account: the title and "Find your first show".
        assertEquals(
            listOf(PodcastPart.TITLE, PodcastPart.NEW_ACCOUNT),
            podcastSections(PodcastHomeState(loaded = true), HomeTopButtons.WITH_NAMES).map { it.part },
        )
    }

    @Test
    fun iconsOnlyMovesEverythingUp46() {
        val names = podcastSections(full(), HomeTopButtons.WITH_NAMES)
        val icons = podcastSections(full(), HomeTopButtons.ICONS_ONLY)
        assertEquals(names.size, icons.size)
        names.zip(icons).forEach { (n, i) ->
            assertEquals(n.part, i.part)
            assertEquals(n.top - 46f, i.top)
            assertEquals(n.height, i.height)
        }
        val noCarry = podcastSections(full().copy(carryOn = emptyList()), HomeTopButtons.ICONS_ONLY)
        assertEquals(-46f, noCarry.first().top)
    }

    @Test
    fun theTitleIsAlwaysAtTheTopAboveTheFirstPart() {
        // With Carry on the title is part of it; without, a title part stands first and the next part starts 17.5 under it.
        val withCarry = podcastSections(full(), HomeTopButtons.WITH_NAMES)
        assertEquals(PodcastPart.CARRY_ON, withCarry.first().part)
        assertTrue(withCarry.none { it.part == PodcastPart.TITLE })

        val noCarry = podcastSections(full().copy(carryOn = emptyList()), HomeTopButtons.WITH_NAMES)
        assertEquals(listOf(PodcastPart.TITLE, PodcastPart.TIME, PodcastPart.SHOWS), noCarry.map { it.part })
        assertEquals(0f, noCarry[0].top)
        // The heading of "How long have you got?" sits where the dial would: 185.5, 17.5 under the title's bottom (168).
        assertEquals(PODCAST_TITLE_TOP + PODCAST_TITLE_HEIGHT + 17.5f, noCarry[1].top + PODCAST_TIME_HEADING_TOP, 0.2f)
        // The same for a list heading when the time part is gone.
        val onlyShows = podcastSections(PodcastHomeState(shows = listOf(show to null)), HomeTopButtons.WITH_NAMES)
        assertEquals(listOf(PodcastPart.TITLE, PodcastPart.SHOWS), onlyShows.map { it.part })
        assertEquals(PODCAST_TITLE_CONTENT_TOP, onlyShows[1].top + PODCAST_LIST_HEADING_TOP, 0.01f)

        // Icons only: the title moves up 46 with everything else, so it lines up with the icons.
        val icons = podcastSections(full().copy(carryOn = emptyList()), HomeTopButtons.ICONS_ONLY)
        assertEquals(-46f, icons[0].top)
        assertEquals(noCarry[1].top - 46f, icons[1].top)
    }

    @Test
    fun theSwapKeepsIdsButReadsFreshEpisodes() {
        val a = episode("a")
        val b = episode("b")
        val c = episode("c")
        val order = swapLead(carryIds(listOf(a, b, c)), 2)
        assertEquals(listOf("c", "b", "a"), order)
        // After a refresh the same ids come with new time left: the order stays, the data is the new one.
        val aLater = a.copy(positionMs = 30 * 60_000L)
        val resolved = resolveCarry(listOf(aLater, b, c), order)
        assertEquals(listOf("c", "b", "a"), resolved.map { it.song.id })
        assertEquals(30 * 60_000L, resolved.last().positionMs)
        // A different set of episodes drops the swap; a fourth episode appearing does not.
        assertEquals(listOf("a", "x", "c"), resolveCarry(listOf(a, episode("x"), c), order).map { it.song.id })
        assertEquals(listOf("c", "b", "a"), resolveCarry(listOf(a, b, c, episode("d")), order).map { it.song.id })
        assertEquals(order, swapLead(order, 0))
        assertEquals(order, swapLead(order, 5))
    }

    @Test
    fun aHeldLayoutIsKeptWhileLoadingAndTakenAgainAfterwards() {
        val held = podcastSections(full(), HomeTopButtons.WITH_NAMES)
        val growing = full(shows = 9)
        assertEquals(held, stablePodcastSections(held, growing, HomeTopButtons.WITH_NAMES, loading = true))
        val after = stablePodcastSections(held, growing, HomeTopButtons.WITH_NAMES, loading = false)
        // Nine chips are five rows: panel 12 + 17.5 + 4 + 5 * 48 + 4 * 8 + 14 = 319.5; the scene adds 6 and 32.
        assertEquals(80f + showsNoteBlock(ShowsMetrics()) + 6f + 319.5f + 32f, after[2].height, 0.01f)
        // The first refresh with nothing to show keeps the Carry on slot, so nothing jumps when it arrives.
        val first = stablePodcastSections(null, PodcastHomeState(loading = true), HomeTopButtons.WITH_NAMES, loading = true)
        assertEquals(listOf(PodcastPart.CARRY_ON), first.map { it.part })
        assertTrue(drawnPodcastSections(first, PodcastHomeState(loading = true)).isEmpty())
    }

    @Test
    fun theWindowAndTheOrderComeFromTheInputsAndTheHeightFollowsThem() {
        // Two shows with news on day 12-10; today is 12-12 or, with a later "today", 20 days on.
        val state =
            PodcastHomeState(
                newEpisodes = listOf(DayGroup(day, listOf(episode("x").copy(showId = "s0"), episode("y").copy(showId = "s1")))),
                shows = List(2) { show.copy(id = "s$it") to null },
            )
        val m = ShowsMetrics()
        val soon = ShowsInputs(today = LocalDate(2026, 12, 12))
        val late = ShowsInputs(today = LocalDate(2026, 12, 30))
        // In the window both are one day scene (2 rows: 2 * 84 + 16 = 184); outside it they are two chips (one panel row).
        assertEquals(80f + 184f, showsHeightOf(state, m, soon))
        // Outside the window nothing is new, so the T77 note is there and pushes the panel down by its block.
        assertEquals(80f + showsNoteBlock(m) + 6f + (12f + 17.5f + 4f + 48f + 14f) + 32f, showsHeightOf(state, m, late)!!, 0.01f)
        assertEquals(80f + 184f, showsHeightOf(state, m, late.copy(windowDays = 30)))
        // Sections use the same numbers, so the part is exactly as tall as the layout says.
        assertEquals(
            showsHeightOf(state, m, late),
            podcastSections(state, HomeTopButtons.WITH_NAMES, m, late).single { it.part == PodcastPart.SHOWS }.height,
        )
    }

    @Test
    fun theDialLightsOneTickAMinute() {
        assertEquals(0, ticksLit(0L))
        assertEquals(1, ticksLit(1L * 60_000L))
        assertEquals(1, ticksLit(30_000L)) // part of a minute counts as the minute
        assertEquals(59, ticksLit(59L * 60_000L))
        assertEquals(60, ticksLit(60L * 60_000L))
        assertEquals(60, ticksLit(61L * 60_000L))
        assertEquals(60, ticksLit(10_000L * 60_000L))
        assertEquals(0, ticksLit(null))
        assertEquals(0, ticksLit(-5L))
    }

    @Test
    fun theDialSaysSixtyPlusAboveAnHour() {
        assertEquals("21", dialNumber(21L * 60_000L))
        assertEquals("60", dialNumber(60L * 60_000L))
        assertEquals("60+", dialNumber(61L * 60_000L))
        assertNull(dialNumber(null))
    }

    @Test
    fun theChosenTimePanelIsNearestAndDrawnLast() {
        for (choice in TimeChoice.entries) {
            val zs = TimeChoice.entries.associateWith { timePanelZ(choice, it) }
            assertEquals(52f, zs.getValue(choice))
            TimeChoice.entries.filter { it != choice }.forEach { assertEquals(-30f, zs.getValue(it)) }
            // Drawn back to front: the chosen one is last, so it is on top.
            assertEquals(choice, timePanelDrawOrder(choice).last())
            assertEquals(TimeChoice.entries.toSet(), timePanelDrawOrder(choice).toSet())
        }
    }

    @Test
    fun theCarryOnPartsStandInTheMockupsDepthOrder() {
        // Nearest first: red play, cubes, episode card, dial, title.
        val depths = listOf(CARRY_PLAY.z, CARRY_CUBE_Z, CARRY_EPISODE.z, CARRY_DIAL.z, CARRY_TITLE.z)
        assertEquals(depths.sortedDescending(), depths)
    }

    @Test
    fun projectionMatchesTheMeasuredZeroTiltBoxes() {
        // Measurements section 3, "computed screen (zero-tilt)".
        val title = projectPlace(CARRY_TITLE, CARRY_ORIGIN_Y)
        assertEquals(32.7f, title.left, 0.15f)
        assertEquals(117.8f, title.top, 0.15f)
        val dial = projectPlace(CARRY_DIAL, CARRY_ORIGIN_Y)
        assertEquals(166.0f, dial.left, 0.15f)
        assertEquals(185.4f, dial.top, 0.15f)
        assertEquals(198.8f, dial.width, 0.15f)
        assertEquals(234.4f, dial.height, 0.15f)
        val episode = projectPlace(CARRY_EPISODE, CARRY_ORIGIN_Y)
        assertEquals(11.9f, episode.left, 0.15f)
        assertEquals(314.6f, episode.top, 0.15f)
        assertEquals(198.6f, episode.width, 0.15f)
        val play = projectPlace(CARRY_PLAY, CARRY_ORIGIN_Y)
        assertEquals(251.1f, play.left, 0.15f)
        assertEquals(415.2f, play.top, 0.15f)
        assertEquals(114.7f, play.width, 0.15f)
    }

    @Test
    fun daysAreNamedInPlainWords() {
        val today = LocalDate(2026, 12, 10) // a Thursday
        assertEquals(DayWord.Today, dayWord(today, today))
        assertEquals(DayWord.Yesterday, dayWord(LocalDate(2026, 12, 9), today))
        assertEquals(DayWord.Weekday(DayOfWeek.MONDAY), dayWord(LocalDate(2026, 12, 7), today))
        assertNull(dayWord(null, today))
        assertNull(dayWord(LocalDate(2026, 11, 1), today))
        assertNull(dayWord(LocalDate(2026, 12, 11), today))
    }

    @Test
    fun minutesRoundUpAndUnknownIsLeftOut() {
        assertEquals(44, wholeMinutes(44L * 60_000L))
        assertEquals(1, wholeMinutes(1L))
        assertNull(wholeMinutes(0L))
        assertNull(wholeMinutes(null))
    }

    @Test
    fun theTimeResultKeepsOneHeightForEveryChoiceAndAlwaysHasAProgressRow() {
        // The result lives in a fixed 176 box for 15, 30, 60+ and "nothing fits"; the bar sits inside it.
        assertEquals(176f, TIME_RESULT.height)
        assertTrue(TIME_PROGRESS_BOTTOM + TIME_PROGRESS_HEIGHT <= TIME_RESULT.height)
        assertTrue(TIME_PROGRESS_LEFT + TIME_PROGRESS_WIDTH <= TIME_RESULT.width - 16f)
        // Started shows the fill, unstarted and unknown show the empty track, never a shorter row.
        assertEquals(0.25f, timeHeardShare(episode("a")))
        assertEquals(0f, timeHeardShare(episode("a").copy(positionMs = null)))
        assertEquals(0f, timeHeardShare(episode("a").copy(lengthMs = null)))
    }

    @Test
    fun theCubesAndTheirShadowFitInsideCarryOnAtEveryPhoneWidth() {
        // The touch area and the floor shadow are laid out in design units and scaled with the width, so the fit holds at each.
        for (width in listOf(320f, 360f, 392f)) {
            val m = homeBMetrics(width)
            val carry = m.dp(PODCAST_CARRY_HEIGHT).value
            assertTrue(m.dp(CARRY_CUBES_END).value <= carry + 0.001f, "cube area at $width")
            assertTrue(m.dp(CARRY_SHADOW_END).value <= carry + 0.001f, "shadow at $width")
        }
        // the next heading starts 30 under Carry on's end, so the shadow keeps clear of it
        assertTrue(PODCAST_CARRY_HEIGHT + PODCAST_TIME_HEADING_TOP > CARRY_SHADOW_END)
    }
}
