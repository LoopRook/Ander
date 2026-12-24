/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: the pure numbers and deck rules of style A's Three for today and It's been a while (measurements sections
 * 4 and 8). Card sizes are design units of the 392 wide phone; text sizes are sp and scale with the phone's text size.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick

const val TODAY_CARD_WIDTH = 368f
const val TODAY_A_CARD_HEIGHT = 470f
const val TODAY_CARD_SIDE = 12f
const val TODAY_CARD_GAP = 12f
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

/** T138: the card's sizes that differ when the phone is held sideways, in design units and sp. */
class TodayACardSize(
    val width: Float,
    val height: Float,
    val side: Float,
    val headingLeft: Float,
    /** The card's top under the part's top. */
    val top: Float,
    val radius: Float,
    val topLineTop: Float,
    val bottomPad: Float,
    val titleSp: Float,
    val titleLines: Int,
    val reasonLines: Int,
    val textGap: Float,
    val buttonsGap: Float,
    val buttonHeight: Float,
)

/** The measured upright card. */
val TodayAUprightCard =
    TodayACardSize(
        width = TODAY_CARD_WIDTH,
        height = TODAY_A_CARD_HEIGHT,
        side = TODAY_CARD_SIDE,
        headingLeft = HOME_A_SIDE_PADDING,
        top = HOME_A_HEADING_HEIGHT + HOME_A_HEADING_GAP,
        radius = TODAY_CARD_RADIUS,
        topLineTop = TODAY_TOP_LINE_TOP,
        bottomPad = TODAY_CARD_PAD,
        titleSp = TODAY_TITLE_SP,
        titleLines = TODAY_TITLE_MAX_LINES,
        reasonLines = TODAY_REASON_MAX_LINES,
        textGap = TODAY_TEXT_GAP,
        buttonsGap = TODAY_BUTTONS_GAP,
        buttonHeight = TODAY_BUTTON_HEIGHT,
    )

private const val SIDEWAYS_CARD_HEIGHT = 246f
private const val SIDEWAYS_CARD_TOP = 46f
private const val SIDEWAYS_CARD_MAX = 440f

/** The part's height sideways: the heading and the card. */
const val TODAY_A_SIDEWAYS_HEIGHT = SIDEWAYS_CARD_TOP + SIDEWAYS_CARD_HEIGHT

/** T138: the wide, low card of the mockup, in a column [column] units wide. Large text ([textFactor]) leaves the reason one line. */
fun todayASidewaysCard(
    column: Float,
    textFactor: Float,
): TodayACardSize =
    TodayACardSize(
        width = minOf(column - TODAY_CARD_SIDE, SIDEWAYS_CARD_MAX),
        height = SIDEWAYS_CARD_HEIGHT,
        side = 0f,
        headingLeft = 8f,
        top = SIDEWAYS_CARD_TOP,
        radius = TODAY_CARD_RADIUS,
        topLineTop = 16f,
        bottomPad = 16f,
        titleSp = 36f,
        titleLines = 2,
        reasonLines = if (textFactor > 1.1f) 1 else 2,
        textGap = 3f,
        buttonsGap = 10f,
        buttonHeight = 48f,
    )

/** How long a dismissed card waits for its replacement before the deck drops it. */
const val TODAY_NOT_TODAY_TIMEOUT_MS = 10_000L

/** The card rows in a fixed order, so "Not today" can replace one kind without moving the others. */
fun todayCards(picks: List<TodayPick>): List<TodayPick> = picks.sortedBy { it.kind.ordinal }

/** The number shown in the corner: the card's place and how many cards there are, as "1 of 3". */
fun todayCounter(
    index: Int,
    count: Int,
): Pair<Int, Int> = (index + 1) to count

/** One dismissed card waiting for the replacement of its kind; it stays drawn with its buttons off until then. */
data class TodayPending(
    val pick: TodayPick,
    val startedAtMs: Long,
)

/**
 * What the deck shows now. [cards] includes the dismissed card while its replacement is pending, [page] is clamped to
 * the cards that exist, and [pendingKind] names the card whose buttons are off. The pick is dropped when its
 * replacement arrives or when [TODAY_NOT_TODAY_TIMEOUT_MS] has passed without one.
 */
data class TodayDeck(
    val cards: List<TodayPick>,
    val page: Int,
    val pendingKind: PickKind?,
)

fun todayDeck(
    picks: List<TodayPick>,
    pending: TodayPending?,
    page: Int,
    nowMs: Long,
): TodayDeck {
    val present = todayCards(picks)
    if (pending == null) {
        return TodayDeck(cards = present, page = clampCardPage(page, present.size), pendingKind = null)
    }
    val replacement = present.firstOrNull { it.kind == pending.pick.kind && it.item.id != pending.pick.item.id }
    if (replacement != null) {
        return TodayDeck(cards = present, page = clampCardPage(page, present.size), pendingKind = null)
    }
    if (nowMs - pending.startedAtMs >= TODAY_NOT_TODAY_TIMEOUT_MS) {
        val left = present.filterNot { it.kind == pending.pick.kind && it.item.id == pending.pick.item.id }
        return TodayDeck(cards = left, page = clampCardPage(page, left.size), pendingKind = null)
    }
    // Until the removal reaches the state, the old pick is still there; either way the same card keeps its place.
    val cards = (present + pending.pick).distinctBy { it.kind }.sortedBy { it.kind.ordinal }
    return TodayDeck(cards = cards, page = clampCardPage(page, cards.size), pendingKind = pending.pick.kind)
}

private fun clampCardPage(
    index: Int,
    count: Int,
): Int = if (count <= 0) 0 else index.coerceIn(0, count - 1)

// ---- It's been a while ----

/** One song row: the cover, then a title and the artist. */
const val USED_A_ROW_HEIGHT = 66f
const val USED_COVER_SIZE = 52f
const val USED_COVER_RADIUS = 9f
const val USED_ROW_SIDE = 20f
const val USED_ROW_GAP = 13f
const val USED_TITLE_SP = 15f
const val USED_SUBTITLE_SP = 13f

/** "It's been a while" shows up to four songs; fewer when there are fewer, none hides the part. */
fun usedRowCount(used: List<SongItem>): Int = used.size.coerceAtMost(HOME_A_USED_MAX)

/** The first artist, or the album when the songs carry no artist, for the line under the title. */
fun usedSongLine(song: SongItem): String {
    val artists = song.artists.joinToString(", ") { it.name.trim() }.trim()
    return artists.ifEmpty { song.album?.name.orEmpty() }
}
