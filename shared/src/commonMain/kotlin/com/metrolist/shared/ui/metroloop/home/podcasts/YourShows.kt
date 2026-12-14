/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76/T80: what "Your shows" knows about each show, and the order both styles draw them in. T80 (round 19) folds the old
 * sideways "New episodes" strip into it: shows with new episodes are rows grouped by the day of their newest one (the three
 * most recent days), then the part-played rows, then one merged grid of chips. The pure rules live here so both styles
 * share them; the heights are in each style's own layout file and the drawing reads the same functions.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.metroloop.home.b.wholeMinutes
import kotlinx.datetime.LocalDate

/** The day groups of Your shows: the three most recent days that have new episodes. */
const val SHOWS_DAY_GROUPS_MAX = 3

/**
 * One saved show and what waits in it. [newCount] is how many unplayed episodes it has inside the "New episodes count
 * for" window. [minutes] is the newest new episode's length when there are new episodes, else the time left of the
 * part-played one; null when unknown. [newestDay] is the day of its newest new episode (null when unknown or when it has
 * none). [newest] is that episode; [partEpisode] is the show's most recently played unfinished one.
 */
data class ShowStatus(
    val show: PodcastItem,
    val newCount: Int,
    val minutes: Int?,
    val partPlayed: Boolean,
    val newestDay: LocalDate? = null,
    val newest: Episode? = null,
    val partEpisode: Episode? = null,
) {
    val waiting: Boolean get() = newCount > 0 || partPlayed

    /** The episode a tap on the row plays: the newest new one, or the part-played one to resume. */
    val playEpisode: Episode? get() = if (newCount > 0) newest else partEpisode
}

private fun Episode.owner(): String? = showId ?: song.podcastId

/**
 * A [ShowStatus] for each of [state]'s shows, in the order [PodcastHomeState.shows] has them. New episodes come newest
 * first, so a show's first one is its newest. An episode that is also in Carry on has been started, so it is not new. A
 * part-played show uses its most recently played unfinished episode. With [windowDays] and [today], a day older than the
 * window is not counted, so a stale state never shows more than the owner's setting allows.
 */
fun showStatuses(
    state: PodcastHomeState,
    windowDays: Int? = null,
    today: LocalDate? = null,
): List<ShowStatus> {
    val started = state.carryOn.mapTo(HashSet()) { it.song.id }
    val counts = HashMap<String, Int>()
    val newest = HashMap<String, Episode>()
    val newestDays = HashMap<String, LocalDate?>()
    for (group in state.newsPool ?: state.newEpisodes) {
        val age = group.day ?: group.seen
        if (windowDays != null && today != null && age != null && today.toEpochDays() - age.toEpochDays() >= windowDays) continue
        for (episode in group.episodes) {
            if (episode.song.id in started) continue
            val id = episode.owner() ?: continue
            if (id !in counts) {
                newest[id] = episode
                newestDays[id] = group.day
            }
            counts[id] = (counts[id] ?: 0) + 1
        }
    }
    val partPlayed = HashMap<String, Episode>()
    for (episode in state.carryOn) {
        val id = episode.owner() ?: continue
        partPlayed.putIfAbsent(id, episode)
    }
    return state.shows.map { (show, _) ->
        val count = counts[show.id] ?: 0
        val unfinished = partPlayed[show.id]
        ShowStatus(
            show = show,
            newCount = count,
            minutes = if (count > 0) wholeMinutes(newest[show.id]?.lengthMs) else unfinished?.let { wholeMinutes(it.leftMs) },
            partPlayed = unfinished != null,
            newestDay = newestDays[show.id],
            newest = newest[show.id],
            partEpisode = unfinished,
        )
    }
}

/** The shows with new episodes that share one day. A show whose newest episode has no readable date is never in a day. */
data class ShowsDayGroup(
    val day: LocalDate,
    val shows: List<ShowStatus>,
)

/** One chip of the merged grid. [newDot] is true for a show with new episodes that fell outside the day groups. */
data class ShowChip(
    val status: ShowStatus,
    val newDot: Boolean,
)

/**
 * Everything Your shows draws, in the order it is drawn: [leading] part-played rows (Time left order only), the day
 * [groups], [trailing] part-played rows (New first order only), then the merged [chips] grid.
 */
data class YourShowsModel(
    val leading: List<ShowStatus> = emptyList(),
    val groups: List<ShowsDayGroup> = emptyList(),
    val trailing: List<ShowStatus> = emptyList(),
    val chips: List<ShowChip> = emptyList(),
) {
    val rowCount: Int get() = leading.size + groups.sumOf { it.shows.size } + trailing.size
    val isEmpty: Boolean get() = rowCount == 0 && chips.isEmpty()
}

/**
 * Splits [statuses] for drawing.
 *
 * - Shows with new episodes are grouped by the day of their newest episode; newest day first, at most [maxGroups] groups.
 *   Inside a day the show with most new episodes comes first, then list order.
 * - Shows with new episodes that fell outside the groups, and those whose newest episode has no readable date (they take
 *   no day slot), are chips with a dot, ahead of every other chip.
 * - A show with no new episodes and a part-played one is a part-played row, least time left first (unknown last): after
 *   the groups in [HomeShowsOrderB.NEW_FIRST], before them in [HomeShowsOrderB.TIME_LEFT].
 * - Every other show is a plain chip, in the order [statuses] had them.
 */
fun yourShowsModel(
    statuses: List<ShowStatus>,
    order: HomeShowsOrderB,
    maxGroups: Int = SHOWS_DAY_GROUPS_MAX,
): YourShowsModel {
    val withNews = statuses.filter { it.newCount > 0 }
    val days =
        withNews
            .mapNotNull { status -> status.newestDay?.let { it to status } }
            .groupBy({ it.first }, { it.second })
            .toList()
            .sortedByDescending { it.first.toEpochDays() }
    val undated = withNews.filter { it.newestDay == null }
    val groups = days.take(maxGroups).map { (day, shows) -> ShowsDayGroup(day, shows.sortedByDescending { it.newCount }) }
    val outside =
        days.drop(maxGroups).flatMap { (_, shows) -> shows.sortedByDescending { it.newCount } } +
            undated.sortedByDescending { it.newCount }
    val others = statuses.filter { it.newCount == 0 }
    val part =
        others
            .filter { it.partPlayed }
            .sortedWith(compareBy<ShowStatus> { it.minutes == null }.thenBy { it.minutes ?: 0 })
    val plain = others.filterNot { it.partPlayed }
    val chips = outside.map { ShowChip(it, newDot = true) } + plain.map { ShowChip(it, newDot = false) }
    return when (order) {
        HomeShowsOrderB.NEW_FIRST -> YourShowsModel(emptyList(), groups, part, chips)
        HomeShowsOrderB.TIME_LEFT -> YourShowsModel(part, groups, emptyList(), chips)
    }
}

/**
 * What the page decides about Your shows besides the state: the sort order, the "New episodes count for" window and the
 * local day. Heights and drawing both build the model from these through [yourShowsModelFor], so they cannot differ.
 */
data class ShowsInputs(
    val order: HomeShowsOrderB = HomeShowsOrderB.NEW_FIRST,
    val windowDays: Int = NEWS_DAYS,
    val today: LocalDate? = null,
)

/** The one place the page's state becomes the model that is measured and drawn. */
fun yourShowsModelFor(
    state: PodcastHomeState,
    inputs: ShowsInputs,
): YourShowsModel = yourShowsModel(showStatuses(state, inputs.windowDays, inputs.today), inputs.order)

/** The other order: one tap goes New first to Time left and back. */
fun nextShowsOrder(order: HomeShowsOrderB): HomeShowsOrderB =
    when (order) {
        HomeShowsOrderB.NEW_FIRST -> HomeShowsOrderB.TIME_LEFT
        HomeShowsOrderB.TIME_LEFT -> HomeShowsOrderB.NEW_FIRST
    }

/** What the sort button says about itself: the order it shows now and the one a tap goes to. */
data class ShowsSortLabel(
    val now: HomeShowsOrderB,
    val next: HomeShowsOrderB,
)

fun showsSortLabel(order: HomeShowsOrderB): ShowsSortLabel = ShowsSortLabel(order, nextShowsOrder(order))

/**
 * The merged grid's rows for [count] chips in [columns] columns: whole rows. The last row has one chip when the count is
 * odd, and that chip takes the full width ([chipGridCells] gives it the whole row).
 */
fun chipGridRows(
    count: Int,
    columns: Int = SHOWS_CHIP_COLUMNS,
): Int = if (count <= 0) 0 else (count + columns - 1) / columns

/** The chips of row [row] (0 based) of the grid, at most [columns] of them. */
fun <T> chipGridRow(
    chips: List<T>,
    row: Int,
    columns: Int = SHOWS_CHIP_COLUMNS,
): List<T> = chips.drop(row * columns).take(columns)

/** One chip of a grid row and its [share] of the row's width (1 is the whole row). */
data class ChipCell<T>(
    val chip: T,
    val share: Float,
)

/**
 * What both home styles draw for row [row] of the grid: each chip with its share of the width. A full row gives each chip
 * an equal share; a lone chip on the last row of an odd count gets the whole row. The drawing takes its widths from here
 * (a share is the chip's weight in the row), so what is tested is what is drawn.
 */
fun <T> chipGridCells(
    chips: List<T>,
    row: Int,
    columns: Int = SHOWS_CHIP_COLUMNS,
): List<ChipCell<T>> {
    val cells = chipGridRow(chips, row, columns)
    return cells.map { ChipCell(it, 1f / cells.size) }
}

/** Chips sit in a fixed grid of this many columns; a long or CJK name is cut with an ellipsis, never wrapped. */
const val SHOWS_CHIP_COLUMNS = 2

/** The smallest a tap target may be, in dp. */
const val SHOWS_MIN_TAP_DP = 48f

/** Text never goes below this many sp when a narrow phone scales the layout down (T77: the mockups' smallest text, 12.5). */
const val SHOWS_MIN_TEXT_SP = 12.5f

/**
 * What the Your shows layout needs to turn design units into the real thing: [scale] is dp per design unit (screen
 * width / 392) and [fontScale] the phone's text size. Text sizes are design sp that scale with [scale] (never under
 * [SHOWS_MIN_TEXT_SP]) and then with [fontScale], geometry grows with [scale], and a tap target is never under 48 dp, so
 * rows, labels and chips are measured here and the page draws them at exactly these heights.
 */
data class ShowsMetrics(
    val scale: Float = 1f,
    val fontScale: Float = 1f,
) {
    /** [dp] as design units. */
    fun units(dp: Float): Float = dp / scale

    /** [designUnits] but never under 48 dp. */
    fun tap(designUnits: Float): Float = maxOf(designUnits, units(SHOWS_MIN_TAP_DP))

    /** The sp to draw a text of [designSp] in: it scales with the layout, and the phone's text size is applied on top. */
    fun sp(designSp: Float): Float = maxOf(designSp * scale, minOf(designSp, SHOWS_MIN_TEXT_SP))

    /** The height in design units of one line of [designSp] text at line height [line], once the phone's text size applies. */
    fun lineUnits(
        designSp: Float,
        line: Float,
    ): Float = units(sp(designSp) * line * fontScale)
}
