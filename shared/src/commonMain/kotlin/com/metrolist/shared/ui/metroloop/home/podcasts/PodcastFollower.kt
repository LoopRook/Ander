/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: the Follow button of the new account page. One save at a time per show (a second tap while it saves does nothing),
 * the button reads [isFollowing] to disable itself, and a failed save is reported once through [onFailure]. The scope is
 * the caller's own (tied to the screen), so a save never outlives the page that asked for it.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.PodcastItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class PodcastFollower(
    private val scope: CoroutineScope,
    /** Saves the show; a failed [Result] (or a thrown error) is a failure. */
    private val save: suspend (PodcastItem) -> Result<*>,
    private val onFailure: () -> Unit,
) {
    private var saving by mutableStateOf(emptySet<String>())

    /** True while [showId] is being saved; the button is disabled then. */
    fun isFollowing(showId: String): Boolean = showId in saving

    fun follow(show: PodcastItem) {
        if (show.id in saving) return
        saving = saving + show.id
        scope.launch {
            try {
                val result = save(show)
                if (result.isFailure) onFailure()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                onFailure()
            } finally {
                saving = saving - show.id
            }
        }
    }
}
