/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T113: how long a press that plays something waits, so the pressed thing can show it.
 */

package com.metrolist.android.ui.metroloop

import com.metrolist.android.playback.PlayerConnection
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** The player says it is loading a moment after it was asked. With nothing to load it never does. */
private const val LOADING_STARTS_MS = 400L
private const val LOADING_MAX_MS = 20_000L

/** Returns when the music asked for has started or has failed. [fetched] is the list it needs first, if it needs one. */
internal suspend fun PlayerConnection.awaitMusic(fetched: Deferred<Boolean>? = null) {
    if (fetched != null && !fetched.await()) return
    withTimeoutOrNull(LOADING_STARTS_MS) { isPlaybackLoading.first { it } } ?: return
    withTimeoutOrNull(LOADING_MAX_MS) { isPlaybackLoading.first { !it } }
}
