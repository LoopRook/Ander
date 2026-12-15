/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: how the web's shared session reaches the player. Both home styles use it.
 */

package com.metrolist.android.ui.metroloop

import com.metrolist.android.playback.PlayerConnection
import com.metrolist.shared.ui.metroloop.home.sound.WebSessionHost
import com.metrolist.shared.ui.metroloop.home.sound.WebSound
import kotlinx.coroutines.flow.StateFlow

class PlayerWebSessionHost(
    private val connection: PlayerConnection,
) : WebSessionHost {
    override val sound: WebSound get() = connection.webSound

    override fun toggleFullSongPause() = connection.togglePlayPause()

    override fun fullSongProgress(): Float = connection.progress.value

    override val playing: StateFlow<Boolean> get() = connection.isPlaying
}
