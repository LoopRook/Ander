/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: the pure numbers of style A's Three for today and You used to play these. Names here are invented.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.PickReason
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TodayALayoutTest {
    private fun pick(
        kind: PickKind,
        id: String,
    ) = TodayPick(
        kind = kind,
        item = AlbumItem(id = id, title = "Album $id", thumbnail = null, artists = emptyList()),
        reason = PickReason.LikedNotRecent,
    )

    private fun songs(count: Int) =
        List(count) { index ->
            SongItem(id = "s$index", title = "Song $index", thumbnail = null, artists = emptyList(), album = null)
        }

    @Test
    fun cardsKeepTheirKindOrderSoNotTodayKeepsTheIndex() {
        val picks =
            listOf(
                pick(PickKind.COME_BACK, "back"),
                pick(PickKind.GO_DEEPER, "deeper"),
                pick(PickKind.SOMEWHERE_NEAR, "near"),
            )
        val cards = todayCards(picks)
        assertEquals(
            listOf(PickKind.GO_DEEPER, PickKind.SOMEWHERE_NEAR, PickKind.COME_BACK),
            cards.map { it.kind },
        )

        // Not today replaces the middle card with another one of the same kind: the middle stays the middle.
        val replaced =
            todayCards(
                cards.filterNot { it.kind == PickKind.SOMEWHERE_NEAR } +
                    pick(PickKind.SOMEWHERE_NEAR, "other"),
            )
        assertEquals(PickKind.SOMEWHERE_NEAR, replaced[1].kind)
        assertEquals("other", replaced[1].item.id)
        assertEquals(1, todayPageAfterNotToday(1, cards.size))
        assertEquals(1, todayPageAfterNotToday(1, replaced.size))
    }

    @Test
    fun swipingMovesOneCardAndTheCounterFollows() {
        assertEquals(1, todayPageAfterSwipe(0, 3, 1))
        assertEquals(0, todayPageAfterSwipe(0, 3, -1))
        assertEquals(2, todayPageAfterSwipe(2, 3, 1))
        assertEquals(0, todayPageAfterSwipe(0, 0, 1))
        assertEquals(1 to 3, todayCounter(0, 3))
        assertEquals(3 to 3, todayCounter(2, 3))
        assertEquals(2 to 2, todayCounter(1, 2))
    }

    @Test
    fun usedShowsUpToFourRows() {
        for (count in 0..6) {
            assertEquals(minOf(count, HOME_A_USED_MAX), usedRowCount(songs(count)))
        }
        assertEquals(listOf(0f, 66f, 132f, 198f), (0..3).map(::usedRowTop))
        assertEquals(0, usedRowCount(emptyList()))
    }

    @Test
    fun aLongTitleAtOnePointThreeKeepsClearOfTheDateLine() {
        // A title three times the mockup's wraps to the three allowed lines; the block must still fit under the date line.
        val normalSpace = todayTextSpace(fontScale = 1f)
        val largeSpace = todayTextSpace(fontScale = 1.3f)
        assertTrue(largeSpace > 0f)
        assertTrue(largeSpace < normalSpace)
        assertTrue(
            todayTextBlockHeight(TODAY_TITLE_MAX_LINES, TODAY_REASON_MAX_LINES, fontScale = 1.3f) <= largeSpace,
        )
        // One line of title plus the reason and buttons is what the measured card shows at rest.
        assertTrue(todayTextBlockHeight(1, 2, fontScale = 1f) <= normalSpace)
    }
}
