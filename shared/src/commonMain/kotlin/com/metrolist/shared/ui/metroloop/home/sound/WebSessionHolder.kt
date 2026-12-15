/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: one [WebSession] for the whole app process, beside HomePicksHolder. Its trail and its pending tap survive turning to
 * the podcast side, opened pages and switching styles. Used from the main thread only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

object WebSessionHolder {
    private var host: WebSessionHost? = null

    /** The session of this app run. Made on first use; only the main thread asks. */
    val session: WebSession by lazy {
        WebSession(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            host = { host },
            sampleSeconds = { clipSecondsOf(Settings.shared.metroLoopSampleSeconds) },
            toggleLike = SongLikeState::toggleLike,
        )
    }

    /** A home style shows the web: it says how to reach the player. A later call replaces an earlier one. */
    fun attach(newHost: WebSessionHost) {
        host = newHost
    }

    /** The style stops showing the web. Only the host that is attached is removed, so a new style's host is not lost. */
    fun detach(oldHost: WebSessionHost) {
        if (host === oldHost) host = null
    }
}
