/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: which move the screen is waiting for. A later tap always wins: every outer or trail tap starts a move of its own, and the
 * answer of an older move is ignored. Pure; both styles use it.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WebMoveTracker {
    private var seq = 0
    private val _tapped = MutableStateFlow<String?>(null)

    /** The artist the owner tapped last, until its web arrives or its move ends: the screen draws it in the middle. */
    val tapped: StateFlow<String?> = _tapped.asStateFlow()

    /** A tap on [artistId] starts a move. The returned number names it; hand it back to [finish]. Taps are never refused. */
    fun begin(artistId: String): Int {
        if (_tapped.value != null) AnderClipLog.webMove("cancelled")
        seq++
        _tapped.value = artistId
        return seq
    }

    /** The move [move] ended. True when it is still the latest, so its result may be used; an older one changes nothing. */
    fun finish(move: Int): Boolean {
        if (move != seq) return false
        _tapped.value = null
        return true
    }

    /** The web's middle is now [centreId]: if that is the artist waited for, the wait is over. */
    fun arrived(centreId: String) {
        if (_tapped.value == centreId) {
            _tapped.value = null
            AnderClipLog.webMove("animation done")
        }
    }
}
