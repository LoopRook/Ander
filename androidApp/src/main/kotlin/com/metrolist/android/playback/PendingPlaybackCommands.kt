package com.metrolist.android.playback

internal class PendingPlaybackCommands {
    private val commands = ArrayDeque<() -> Unit>()
    var ready = false
        private set

    fun defer(command: () -> Unit): Boolean {
        if (ready) return false
        commands.addLast(command)
        return true
    }

    fun connected() {
        ready = true
        while (ready && commands.isNotEmpty()) commands.removeFirst().invoke()
    }

    fun disconnected() {
        ready = false
    }

    fun clear() = commands.clear()
}

/**
 * MetroLoop: T85/T103. One waiting request: a newer one replaces it. It waits until the player is there and then runs;
 * the caller clears it when the wait gets too long.
 */
internal class LatestRequest {
    private var request: (() -> Unit)? = null

    val pending: Boolean get() = request != null

    fun set(request: () -> Unit) {
        this.request = request
    }

    fun run() {
        val waiting = request ?: return
        request = null
        waiting()
    }

    fun clear() {
        request = null
    }
}
