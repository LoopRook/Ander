/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: the pure numbers of style A's Three for today and You used to play these (measurements sections 4 and 8).
 * Card sizes are design units of the 392 wide phone; text sizes are sp and scale with the phone's text size.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick

const val TODAY_CARD_WIDTH = 368f
const val TODAY_A_CARD_HEIGHT = 470f
const val TODAY_CARD_SIDE = 12f
const val TODAY_CARD_RADIUS = 32f
const val TODAY_CARD_PAD = 22f
const val TODAY_TOP_LINE_TOP = 20f
const val TODAY_TOP_LINE_SP = 15f
const val TODAY_TOP_LINE_LINE_FACTOR = 1.4f
const val TODAY_TITLE_SP = 42f
const val TODAY_TITLE_LINE_FACTOR = 0.98f
const val TODAY_TITLE_MAX_LINES = 3
const val TODAY_REASON_SP = 15f
const val TODAY_REASON_LINE_FACTOR = 1.4f
const val TODAY_REASON_MAX_LINES = 2
const val TODAY_TEXT_GAP = 10f
const val TODAY_BUTTONS_GAP = 18f
const val TODAY_BUTTON_HEIGHT = 52f
const val TODAY_BUTTON_RADIUS = 26f
const val TODAY_BUTTON_SIDE = 24f
const val TODAY_BUTTON_MAX_WIDTH = 160f

/** The card rows in a fixed order, so "Not today" can replace one kind without moving the others. */
fun todayCards(picks: List<TodayPick>): List<TodayPick> = picks.sortedBy { it.kind.ordinal }

/** The number shown in the corner: the card's place and how many cards there are, as "1 of 3". */
fun todayCounter(
    index: Int,
    count: Int,
): Pair<Int, Int> = (index + 1) to count

/** The page after a swipe, kept inside the deck; a swipe never rejects a pick. */
fun todayPageAfterSwipe(
    index: Int,
    count: Int,
    delta: Int,
): Int = clampCardPage(index + delta, count)

/** "Not today" replaces the pick at the same place, so the page stays where it was. */
fun todayPageAfterNotToday(
    index: Int,
    count: Int,
): Int = clampCardPage(index, count)

private fun clampCardPage(
    index: Int,
    count: Int,
): Int = if (count <= 0) 0 else index.coerceIn(0, count - 1)

/**
 * Height the card's text block may use: from under the date line to the bottom padding. The date line's own text
 * grows with the phone's text size, so the room left for the title shrinks with it.
 */
fun todayTextSpace(fontScale: Float): Float =
    TODAY_A_CARD_HEIGHT -
        (TODAY_TOP_LINE_TOP + TODAY_TOP_LINE_SP * TODAY_TOP_LINE_LINE_FACTOR * fontScale) -
        TODAY_CARD_PAD

/** Height of the bottom block: title lines, the reason, the gap and the buttons. */
fun todayTextBlockHeight(
    titleLines: Int,
    reasonLines: Int,
    fontScale: Float,
): Float =
    titleLines * TODAY_TITLE_SP * TODAY_TITLE_LINE_FACTOR * fontScale +
        TODAY_TEXT_GAP +
        reasonLines * TODAY_REASON_SP * TODAY_REASON_LINE_FACTOR * fontScale +
        TODAY_BUTTONS_GAP +
        TODAY_BUTTON_HEIGHT

// ---- You used to play these ----

/** One song row: the cover, then a title and the artist. */
const val USED_A_ROW_HEIGHT = 66f
const val USED_COVER_SIZE = 52f
const val USED_COVER_RADIUS = 9f
const val USED_ROW_SIDE = 20f
const val USED_ROW_GAP = 13f
const val USED_TITLE_SP = 15f
const val USED_SUBTITLE_SP = 13f

/** "You used to play these" shows up to four songs; fewer when there are fewer, none hides the part. */
fun usedRowCount(used: List<SongItem>): Int = used.size.coerceAtMost(HOME_A_USED_MAX)

/** The row's top inside the part, under its heading. */
fun usedRowTop(row: Int): Float = row * USED_A_ROW_HEIGHT

/** The first artist, or the album when the songs carry no artist, for the line under the title. */
fun usedSongLine(song: SongItem): String {
    val artists = song.artists.joinToString(", ") { it.name.trim() }.trim()
    return artists.ifEmpty { song.album?.name.orEmpty() }
}
