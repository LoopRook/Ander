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
 * MetroLoop: T85. One waiting request: a newer one replaces it, and one that waited longer than it may is dropped, so a clip
 * never starts long after its tap.
 */
internal class LatestRequest(
    private val now: () -> Long,
) {
    private var request: (() -> Unit)? = null
    private var since = 0L
    private var maxWaitMs = 0L

    fun set(
        maxWaitMs: Long,
        request: () -> Unit,
    ) {
        this.request = request
        this.maxWaitMs = maxWaitMs
        since = now()
    }

    fun run() {
        val waiting = request ?: return
        request = null
        if (now() - since <= maxWaitMs) waiting()
    }

    fun clear() {
        request = null
    }
}
