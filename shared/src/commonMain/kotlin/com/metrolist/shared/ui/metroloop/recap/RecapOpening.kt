/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: each opening of the recap starts at its first page.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlin.random.Random

/** Tells one opening of the story from the next. The navigator reports each one. */
internal object RecapOpenings {
    /** Null until the story is opened in this process, so a story that Android brings back after freeing memory keeps its page. */
    var latest by mutableStateOf<Long?>(null)

    /** Random and not counted, because a story from an earlier process may come back with that process's number. */
    fun opened() {
        latest = Random.nextLong()
    }
}

/**
 * Forgets what [content] saved in an earlier opening. The navigator keeps a closed page's state for its forward history, so the
 * story would open again on the page it was left at, with its music already "started".
 *
 * This goes by the opening and not by the closing: seen from in here, a story that is closed and a screen that Android takes
 * down to turn it look the same.
 */
@Composable
internal fun FreshEachOpening(
    /** Off on Metrolist's own look, which keeps its page. */
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val latest = RecapOpenings.latest
    var mine by rememberSaveable { mutableStateOf(latest) }
    if (enabled && latest != null && mine != latest) mine = latest
    key(mine) { content() }
}
