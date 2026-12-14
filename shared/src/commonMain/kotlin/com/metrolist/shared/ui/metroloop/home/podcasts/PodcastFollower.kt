/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: the Follow button of the new account page. One save at a time per show (a second tap does nothing), and the button
 * stays disabled from the first tap until the save fails: when it works the page drops the pick (the show is now followed),
 * so a re-tap inside the page's refresh delay can never send a second like or a false failure message. The save runs through
 * [launch] (the podcast side's own process scope), so leaving the page after the tap cannot cut it between the server like
 * and the local save. A failed save is reported once through [onFailure], which must be safe to call with no screen.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import androidx.compose.runtime.mutableStateMapOf
import com.metrolist.shared.model.PodcastItem
import kotlinx.coroutines.CancellationException

class PodcastFollower(
    /** Starts the save in a scope that outlives the page. */
    private val launch: (suspend () -> Unit) -> Unit,
    /** Saves the show; a failed [Result] (or a thrown error) is a failure. */
    private val save: suspend (PodcastItem) -> Result<*>,
    private val onFailure: () -> Unit,
) {
    private val asked = mutableStateMapOf<String, Boolean>()

    /** True from the tap until a failed save; the button is disabled then. */
    fun isFollowing(showId: String): Boolean = asked.containsKey(showId)

    fun follow(show: PodcastItem) {
        if (asked.containsKey(show.id)) return
        asked[show.id] = true
        launch {
            try {
                if (save(show).isFailure) fail(show.id)
            } catch (cancelled: CancellationException) {
                asked.remove(show.id)
                throw cancelled
            } catch (_: Exception) {
                fail(show.id)
            }
        }
    }

    private fun fail(showId: String) {
        asked.remove(showId)
        try {
            onFailure()
        } catch (_: Exception) {
            // No screen to tell: the button is free again, which is all there is to show.
        }
    }
}
