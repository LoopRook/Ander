/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: the deck rules of style A's Three for today and the row count of You used to play these. Names here are invented.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.PickReason
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import kotlin.test.Test
import kotlin.test.assertEquals

class TodayALayoutTest {
    private fun pick(
        kind: PickKind,
        id: String,
    ) = TodayPick(
        kind = kind,
        item = AlbumItem(id = id, title = "Album $id", thumbnail = null, artists = emptyList()),
        reason = PickReason.LikedNotRecent,
    )

    private fun cards() =
        todayCards(
            listOf(
                pick(PickKind.COME_BACK, "back"),
                pick(PickKind.GO_DEEPER, "deeper"),
                pick(PickKind.SOMEWHERE_NEAR, "near"),
            ),
        )

    private fun without(
        cards: List<TodayPick>,
        index: Int,
    ) = cards.filterIndexed { position, _ -> position != index }

    private fun songs(count: Int) =
        List(count) { index ->
            SongItem(id = "s$index", title = "Song $index", thumbnail = null, artists = emptyList(), album = null)
        }

    @Test
    fun cardsKeepTheirKindOrder() {
        assertEquals(
            listOf(PickKind.GO_DEEPER, PickKind.SOMEWHERE_NEAR, PickKind.COME_BACK),
            cards().map { it.kind },
        )
    }

    @Test
    fun notTodayKeepsTheCardAndTheCounterOnEveryPage() {
        for (page in 0..2) {
            val before = cards()
            val pending = TodayPending(before[page], startedAtMs = 1_000L)

            // The state still holds the old pick: the deck is unchanged and its buttons are the only change.
            val untouched = todayDeck(before, pending, page, nowMs = 2_000L)
            assertEquals(before.map { it.item.id }, untouched.cards.map { it.item.id })
            assertEquals(page, untouched.page)
            assertEquals(before[page].kind, untouched.pendingKind)
            assertEquals(page + 1 to 3, todayCounter(untouched.page, untouched.cards.size))

            // HomePicks removes the pick before the replacement is fetched: the card stays drawn in its place.
            val afterRemoval = todayDeck(without(before, page), pending, page, nowMs = 2_000L)
            assertEquals(3, afterRemoval.cards.size)
            assertEquals(before.map { it.kind }, afterRemoval.cards.map { it.kind })
            assertEquals(before[page].item.id, afterRemoval.cards[page].item.id)
            assertEquals(page, afterRemoval.page)
            assertEquals(before[page].kind, afterRemoval.pendingKind)
            assertEquals(page + 1 to 3, todayCounter(afterRemoval.page, afterRemoval.cards.size))
        }
    }

    @Test
    fun theReplacementTakesTheSamePlaceOnEveryPage() {
        for (page in 0..2) {
            val before = cards()
            val pending = TodayPending(before[page], startedAtMs = 1_000L)
            val replacement = pick(before[page].kind, "new-$page")
            val picks = todayCards(without(before, page) + replacement)

            val deck = todayDeck(picks, pending, page, nowMs = 2_000L)
            assertEquals(3, deck.cards.size)
            assertEquals(replacement.item.id, deck.cards[page].item.id)
            assertEquals(page, deck.page)
            assertEquals(null, deck.pendingKind)
            assertEquals(page + 1 to 3, todayCounter(deck.page, deck.cards.size))
        }
    }

    @Test
    fun aMissingReplacementShrinksTheDeckAndClampsThePage() {
        for (page in 0..2) {
            val before = cards()
            val pending = TodayPending(before[page], startedAtMs = 1_000L)
            val timedOut = 1_000L + TODAY_NOT_TODAY_TIMEOUT_MS

            val deck = todayDeck(without(before, page), pending, page, nowMs = timedOut)
            val clamped = minOf(page, 1)
            assertEquals(2, deck.cards.size)
            assertEquals(clamped, deck.page)
            assertEquals(null, deck.pendingKind)
            assertEquals(clamped + 1 to 2, todayCounter(deck.page, deck.cards.size))
        }
    }

    @Test
    fun aPendingCardKeepsTheSectionWhileTheStateHasNoPicks() {
        val empty = HomePicksState(today = emptyList())
        assertEquals(false, homeASections(empty).any { it.part == HomeAPart.TODAY })
        val held = homeASections(empty, todayPending = true)
        assertEquals(true, held.any { it.part == HomeAPart.TODAY })
        val drawn = drawnHomeASections(held, empty, todayPending = true)
        assertEquals(true, drawn.any { it.part == HomeAPart.TODAY })
        // The timeout clears the mark: with no picks left, the part goes as it does in style B.
        assertEquals(false, homeAPartHasData(HomeAPart.TODAY, empty))
    }

    @Test
    fun usedShowsUpToFourRows() {
        for (count in 0..6) {
            assertEquals(minOf(count, HOME_A_USED_MAX), usedRowCount(songs(count)))
        }
        assertEquals(0, usedRowCount(emptyList()))
    }
}
