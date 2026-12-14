/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T80: swiping a part-played item away. What is hidden, what Undo can still take back, when the five seconds end, and what
 * leaves every part of the page. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.db.entities.isEpisodeComplete
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PlayedSwipesTest {
    private fun episode(
        id: String,
        lengthMin: Int? = 40,
        positionMin: Int? = 10,
    ) = Episode(
        song = SongItem(id = id, title = "Episode $id", thumbnail = null, artists = emptyList(), album = null),
        showId = "show",
        lengthMs = lengthMin?.let { it * 60_000L },
        positionMs = positionMin?.let { it * 60_000L },
        lastPlayed = 1L,
    )

    private val start = 1_000_000L

    @Test
    fun theUndoBarLastsFiveSeconds() {
        assertEquals(5_000L, UNDO_MS)
    }

    @Test
    fun anEpisodeIsPlayedAtItsFullLengthAndOnlyWhenItsLengthIsKnown() {
        assertEquals(40 * 60_000L, playedPositionMs(episode("a")))
        assertNull(playedPositionMs(episode("a", lengthMin = null)))
        assertNull(playedPositionMs(episode("a", lengthMin = 0)))
        assertTrue(canMarkPlayed(episode("a")))
        assertFalse(canMarkPlayed(episode("a", lengthMin = null)))
        // Written at the full length, the phone's own rule (under thirty seconds left) reads it as finished.
        assertTrue(isEpisodeComplete(playedPositionMs(episode("a")), 40 * 60_000L))
    }

    @Test
    fun aSwipeHidesTheEpisodeAndOffersUndo() {
        val state = PlayedSwipeState().markPlayed(episode("a"), start)
        assertTrue(state.isHidden("a", start))
        assertTrue(state.isHidden("a", start + 4_999L))
        assertFalse(state.isHidden("a", start + 5_000L))
        assertFalse(state.isHidden("b", start))
        val offer = state.undoable(start + 100L)!!
        assertEquals("a", offer.episode.song.id)
        assertEquals(40 * 60_000L, offer.playedPositionMs)
        assertEquals(start + 5_000L, offer.expiresAt)
    }

    @Test
    fun anEpisodeWithNoSavedPositionStillOffersUndoAndTheOfferKeepsNoPositionOfItsOwn() {
        // The position to give back is read by the writer when it marks, so the offer holds only what was written.
        val state = PlayedSwipeState().markPlayed(episode("a", positionMin = null), start)
        assertEquals(40 * 60_000L, state.undoable(start)!!.playedPositionMs)
    }

    @Test
    fun anEpisodeWithAnUnknownLengthChangesNothing() {
        val before = PlayedSwipeState()
        val after = before.markPlayed(episode("a", lengthMin = null), start)
        assertEquals(before, after)
        assertNull(after.undoable(start))
        assertTrue(after.hidden.isEmpty())
    }

    @Test
    fun undoShowsTheEpisodeAgainAndTheOfferIsSpent() {
        val state = PlayedSwipeState().markPlayed(episode("a"), start)
        val undone = state.undo(start + 2_000L)
        assertFalse(undone.isHidden("a", start + 2_000L))
        assertNull(undone.offer)
        assertTrue(undone.hidden.isEmpty())
        // A second Undo has nothing to take back.
        assertEquals(undone, undone.undo(start + 2_500L))
    }

    @Test
    fun aLateUndoChangesNothingToTheEpisode() {
        val state = PlayedSwipeState().markPlayed(episode("a"), start)
        val late = state.undo(start + 5_000L)
        assertNull(late.offer)
        assertFalse(late.isHidden("a", start + 5_000L))
        assertNull(state.undoable(start + 5_000L))
        // Late is not the same as undone: the episode was not brought back, only the bar and the hiding ended.
        assertTrue(late.hidden.isEmpty())
    }

    @Test
    fun aNewerSwipeReplacesTheOfferAndOnlyTheLastOneCanBeUndone() {
        val first = PlayedSwipeState().markPlayed(episode("a"), start)
        val both = first.markPlayed(episode("b", positionMin = 30), start + 1_000L)
        assertEquals(
            "b",
            both
                .undoable(start + 1_000L)!!
                .episode.song.id,
        )
        assertEquals(setOf("a", "b"), both.hidden.keys)
        val undone = both.undo(start + 1_500L)
        assertFalse(undone.isHidden("b", start + 1_500L))
        // "a" stays hidden for its own five seconds, then the phone's own progress is the only truth.
        assertTrue(undone.isHidden("a", start + 1_500L))
        assertFalse(undone.isHidden("a", start + 5_000L))
    }

    @Test
    fun expireDropsWhatIsOutOfTimeAndTheNextExpiryIsTheEarliest() {
        val state = PlayedSwipeState().markPlayed(episode("a"), start).markPlayed(episode("b"), start + 1_000L)
        assertEquals(start + 5_000L, state.nextExpiry())
        val mid = state.expire(start + 5_000L)
        assertEquals(setOf("b"), mid.hidden.keys)
        assertEquals(
            "b",
            mid.offer
                ?.episode
                ?.song
                ?.id,
        )
        assertEquals(start + 6_000L, mid.nextExpiry())
        val end = mid.expire(start + 6_000L)
        assertTrue(end.hidden.isEmpty())
        assertNull(end.offer)
        assertNull(end.nextExpiry())
        assertNull(PlayedSwipeState().nextExpiry())
    }

    @Test
    fun aSwipedEpisodeLeavesEveryPartOfThePage() {
        val a = episode("a")
        val b = episode("b")
        val c = episode("c")
        val state =
            PodcastHomeState(
                carryOn = listOf(a, b),
                newEpisodes =
                    listOf(
                        DayGroup(LocalDate(2026, 12, 10), listOf(a, c)),
                        DayGroup(LocalDate(2026, 12, 9), listOf(a)),
                    ),
                newsPool =
                    listOf(
                        DayGroup(LocalDate(2026, 12, 10), listOf(a, c)),
                        DayGroup(LocalDate(2026, 11, 20), listOf(a)),
                    ),
                saved = listOf(a, c),
                suggestedEpisodes = listOf(a, b),
            )
        val without = state.without(setOf("a"))
        assertEquals(listOf("b"), without.carryOn.map { it.song.id })
        // A day left with nothing is dropped; the rest of the day stays.
        assertEquals(listOf(listOf("c")), without.newEpisodes.map { group -> group.episodes.map { it.song.id } })
        // The 30 day pool Your shows counts from loses it too.
        assertEquals(listOf(listOf("c")), without.newsPool!!.map { group -> group.episodes.map { it.song.id } })
        assertEquals(listOf("c"), without.saved.map { it.song.id })
        assertEquals(listOf("b"), without.suggestedEpisodes.map { it.song.id })
        // Nothing hidden: the very same state comes back.
        assertSame(state, state.without(emptySet()))
    }

    @Test
    fun aSwipeCountsOnlyPastTheThresholdAndThresholdsAreAtLeast48Dp() {
        assertTrue(swipeDismisses(120f, 90f))
        assertTrue(swipeDismisses(-120f, 90f))
        assertTrue(swipeDismisses(90f, 90f))
        assertFalse(swipeDismisses(89f, 90f))
        assertFalse(swipeDismisses(-10f, 90f))
        assertEquals(90f, swipeThresholdDp(1f))
        assertEquals(90f * 320f / 392f, swipeThresholdDp(320f / 392f), 0.001f)
        // A very small scale still asks for a swipe a finger can make.
        assertEquals(48f, swipeThresholdDp(0.4f))
    }
}
