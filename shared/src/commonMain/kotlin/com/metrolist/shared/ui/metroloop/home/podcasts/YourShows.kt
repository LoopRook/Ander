/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: what "Your shows" knows about each show, and the order both styles draw them in. A show is waiting when it has
 * new episodes or a part-played one; every other show is caught up. The pure rules live here so both styles share them.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.metroloop.home.b.wholeMinutes

/**
 * One saved show and what waits in it. [newCount] is how many new episodes it has. [minutes] is the newest new
 * episode's length when there are new episodes, else the time left of the part-played one; null when unknown.
 */
data class ShowStatus(
    val show: PodcastItem,
    val newCount: Int,
    val minutes: Int?,
    val partPlayed: Boolean,
) {
    val waiting: Boolean get() = newCount > 0 || partPlayed
}

/** The shows with something waiting, in the chosen order, and the caught-up shows in the order [statuses] had them. */
data class ShowsSplit(
    val waiting: List<ShowStatus>,
    val caughtUp: List<ShowStatus>,
)

private fun Episode.owner(): String? = showId ?: song.podcastId

/**
 * A [ShowStatus] for each of [state]'s shows, in the order [PodcastHomeState.shows] has them. New episodes come newest
 * first, so a show's first one is its newest. A part-played show uses its most recently played unfinished episode.
 */
fun showStatuses(state: PodcastHomeState): List<ShowStatus> {
    val counts = HashMap<String, Int>()
    val newestLength = HashMap<String, Int?>()
    for (group in state.newEpisodes) {
        for (episode in group.episodes) {
            val id = episode.owner() ?: continue
            if (id !in counts) newestLength[id] = wholeMinutes(episode.lengthMs)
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
            minutes = if (count > 0) newestLength[show.id] else unfinished?.let { wholeMinutes(it.leftMs) },
            partPlayed = unfinished != null,
        )
    }
}

/**
 * Splits [statuses] and orders the waiting ones. New first: shows with new episodes (most new first), then part-played
 * shows by time left. Time left: every waiting show, least time first. A show whose time is unknown goes after the
 * ones that have one. Equal shows keep the order [statuses] had. Caught-up shows are never in [ShowsSplit.waiting].
 */
fun splitShows(
    statuses: List<ShowStatus>,
    order: HomeShowsOrderB,
): ShowsSplit {
    val waiting = statuses.filter { it.waiting }
    val byTime = compareBy<ShowStatus> { it.minutes == null }.thenBy { it.minutes ?: 0 }
    val ordered =
        when (order) {
            HomeShowsOrderB.TIME_LEFT -> {
                waiting.sortedWith(byTime)
            }

            HomeShowsOrderB.NEW_FIRST -> {
                waiting.filter { it.newCount > 0 }.sortedByDescending { it.newCount } +
                    waiting.filter { it.newCount == 0 }.sortedWith(byTime)
            }
        }
    return ShowsSplit(ordered, statuses.filterNot { it.waiting })
}

/** The other order: one tap goes New first to Time left and back. */
fun nextShowsOrder(order: HomeShowsOrderB): HomeShowsOrderB =
    when (order) {
        HomeShowsOrderB.NEW_FIRST -> HomeShowsOrderB.TIME_LEFT
        HomeShowsOrderB.TIME_LEFT -> HomeShowsOrderB.NEW_FIRST
    }

/** How many rows [count] chips need in a grid of [columns]: always whole rows, whatever the names say. */
fun chipGridRows(
    count: Int,
    columns: Int = SHOWS_CHIP_COLUMNS,
): Int = if (count <= 0) 0 else (count + columns - 1) / columns

/** Caught-up chips sit in a fixed grid of this many columns; a long or CJK name is cut with an ellipsis, never wrapped. */
const val SHOWS_CHIP_COLUMNS = 2

/** The smallest a tap target may be, in dp. */
const val SHOWS_MIN_TAP_DP = 48f

/**
 * What the Your shows layout needs to turn design units into the real thing: [scale] is dp per design unit (screen
 * width / 392) and [fontScale] the phone's text size. Text is sp and grows with [fontScale], geometry grows with
 * [scale], and a tap target is never under 48 dp, so rows and chips are measured here and the page draws them at
 * exactly these heights.
 */
data class ShowsMetrics(
    val scale: Float = 1f,
    val fontScale: Float = 1f,
) {
    /** [dp] as design units. */
    fun units(dp: Float): Float = dp / scale

    /** [designUnits] but never under 48 dp. */
    fun tap(designUnits: Float): Float = maxOf(designUnits, units(SHOWS_MIN_TAP_DP))

    /** The height in design units of [sp] of text at its line height, once the phone's text size is applied. */
    fun text(sp: Float): Float = units(sp * fontScale)
}

