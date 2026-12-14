/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: which empty state the podcast side shows and which of its parts stay hidden: the new account page, the empty
 * "How long have you got?" and the "nothing new" line of Your shows. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeShowsOrderB
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastEmptyStatesTest {
    private val today = LocalDate(2026, 12, 14)

    private fun show(id: String) = PodcastItem(id = id, title = "Show $id", thumbnail = null)

    private fun episode(
        id: String,
        showId: String,
    ) = Episode(
        song = SongItem(id = id, title = "Episode $id", thumbnail = null, artists = emptyList(), album = null),
        showId = showId,
        lengthMs = 30 * 60_000L,
        positionMs = null,
        lastPlayed = null,
    )

    private fun withShows(
        vararg ids: String,
        news: List<DayGroup> = emptyList(),
    ) = PodcastHomeState(shows = ids.map { show(it) to null }, newEpisodes = news)

    // ---- 1. new account ----

    @Test
    fun newAccountShowsWhenNoShowIsFollowed() {
        assertTrue(showNewAccount(PodcastHomeState(loaded = true)))
    }

    @Test
    fun newAccountWaitsForTheFirstRefreshSoItDoesNotFlash() {
        assertFalse(showNewAccount(PodcastHomeState(loading = true, loaded = true)))
    }

    @Test
    fun newAccountIsGoneAsSoonAsOneShowIsFollowed() {
        assertFalse(showNewAccount(withShows("a").copy(loaded = true)))
    }

    @Test
    fun newAccountStaysWhenOnlyEpisodesWereStartedOrSaved() {
        val started = PodcastHomeState(carryOn = listOf(episode("e1", "x")), saved = listOf(episode("e2", "y")), loaded = true)
        assertTrue(showNewAccount(started))
    }

    @Test
    fun newAccountWaitsForAReadThatSucceeded() {
        // The default state is "not read yet" (or the first read failed), which says nothing about the owner's shows.
        assertFalse(showNewAccount(PodcastHomeState()))
    }

    @Test
    fun anOwnerWhoseOnlyShowsAreBlockedIsNotANewAccount() {
        // The block rules hid every followed show: they do follow shows, so "Find your first show" would be wrong, and the
        // picks could point at what they blocked. The page is hidden instead.
        assertFalse(showNewAccount(PodcastHomeState(loaded = true, blockedShows = 2)))
    }

    @Test
    fun picksAreHiddenWhenYouTubeMusicOfferedNone() {
        assertTrue(newAccountPicks(PodcastHomeState()).isEmpty())
    }

    @Test
    fun picksAreCappedAtSix() {
        val many = PodcastHomeState(suggested = (1..9).map { show("p$it") })
        assertEquals(listOf("p1", "p2", "p3", "p4", "p5", "p6"), newAccountPicks(many).map { it.id })
    }

    // ---- 2. How long have you got?, nothing fits ----

    private fun offersOnly(vararg open: TimeChoice): (TimeChoice) -> Episode? =
        { choice -> if (choice in open) episode("o", "s") else null }

    @Test
    fun tryButtonOffersTheNextLongerTimeThatHasSomething() {
        assertEquals(TimeChoice.THIRTY, tryNextChoice(TimeChoice.FIFTEEN, offersOnly(TimeChoice.THIRTY, TimeChoice.HOUR_PLUS)))
    }

    @Test
    fun tryButtonSkipsATimeThatAlsoHasNothing() {
        assertEquals(TimeChoice.HOUR_PLUS, tryNextChoice(TimeChoice.FIFTEEN, offersOnly(TimeChoice.HOUR_PLUS)))
    }

    @Test
    fun tryButtonIsHiddenWhenNothingLongerHasAnything() {
        assertNull(tryNextChoice(TimeChoice.FIFTEEN, offersOnly()))
        assertNull(tryNextChoice(TimeChoice.THIRTY, offersOnly(TimeChoice.FIFTEEN)))
    }

    @Test
    fun tryButtonIsHiddenOnTheLongestTime() {
        assertNull(tryNextChoice(TimeChoice.HOUR_PLUS, offersOnly(TimeChoice.FIFTEEN, TimeChoice.THIRTY)))
    }

    // ---- 3. new episodes, nothing new ----

    @Test
    fun nothingNewSaysTheOwnersWindowWhenShowsHaveNoNews() {
        val inputs = ShowsInputs(HomeShowsOrderB.NEW_FIRST, windowDays = 7, today = today)
        assertEquals(7, nothingNewDays(withShows("a", "b"), inputs))
        assertEquals(14, nothingNewDays(withShows("a"), inputs.copy(windowDays = 14)))
    }

    @Test
    fun nothingNewIsHiddenWithoutShows() {
        assertNull(nothingNewDays(PodcastHomeState(), ShowsInputs(today = today)))
    }

    @Test
    fun nothingNewIsHiddenWhenAnyShowHasANewEpisode() {
        val news = listOf(DayGroup(today, listOf(episode("n1", "a"))))
        assertNull(nothingNewDays(withShows("a", "b", news = news), ShowsInputs(today = today)))
    }

    @Test
    fun anEpisodeOlderThanTheWindowIsNotNews() {
        val old = LocalDate.fromEpochDays(today.toEpochDays() - 9)
        val news = listOf(DayGroup(old, listOf(episode("n1", "a"))))
        assertEquals(7, nothingNewDays(withShows("a", news = news), ShowsInputs(windowDays = 7, today = today)))
    }

    @Test
    fun nothingNewIsHiddenWhenTheNewestEpisodeHasNoReadableDay() {
        // Undated news still counts as news: it is a dotted chip, so "nothing new" would be untrue.
        val news = listOf(DayGroup(null, listOf(episode("n1", "a"))))
        assertNull(nothingNewDays(withShows("a", news = news), ShowsInputs(today = today)))
    }
}
