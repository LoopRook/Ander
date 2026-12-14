/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: the plain rules of the podcast side's empty states (empty-states-v2, fitted to round 19). Which state shows, and
 * which of its parts stay hidden because there is nothing true to say. Both home styles read these.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import com.metrolist.shared.model.PodcastItem

/** The picks on the new account page: the Podcasts page's shows, at most this many. */
const val NEW_ACCOUNT_PICKS_MAX = SUGGESTED_SHOWS_MAX

/**
 * True when the page shows "Find your first show": the phone has been read and the owner follows no show. It waits for the
 * first successful read (a slow or failed read is not "no shows"), and it is not shown when the owner does follow shows
 * that the block rules hide: they are not a new account, and the picks could point at what they blocked. Started or saved
 * episodes do not count as a followed show.
 */
fun showNewAccount(state: PodcastHomeState): Boolean =
    state.loaded && !state.loading && state.shows.isEmpty() && state.blockedShows == 0

/** The picks of the new account page; empty when YouTube Music offered none, and then the part is not drawn. */
fun newAccountPicks(state: PodcastHomeState): List<PodcastItem> = state.suggested.take(NEW_ACCOUNT_PICKS_MAX)

/**
 * The button of an empty "How long have you got?": the next longer time that has something to play, or null (no button)
 * when nothing longer has anything, or when [choice] is already the longest.
 */
fun tryNextChoice(
    choice: TimeChoice,
    offers: (TimeChoice) -> Episode?,
): TimeChoice? = TimeChoice.entries.filter { it.ordinal > choice.ordinal }.firstOrNull { offers(it) != null }

/**
 * The number of days to say "Nothing new in N days." with, or null when that would be untrue or pointless: the owner
 * follows no show (the new account page speaks then), or some show has a new episode inside the window.
 */
fun nothingNewDays(
    state: PodcastHomeState,
    inputs: ShowsInputs,
): Int? {
    if (state.shows.isEmpty()) return null
    if (showStatuses(state, inputs.windowDays, inputs.today).any { it.newCount > 0 }) return null
    return inputs.windowDays
}
