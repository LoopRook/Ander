/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: when the clip player may be warmed up ahead of the first clip. Pure; the service reads the facts.
 */

package com.metrolist.shared.ui.metroloop.home.sound

/** What the phone says about its network right now. */
data class WarmUpFacts(
    val connected: Boolean,
    val metered: Boolean,
    val dataSaverOn: Boolean,
)

/** No warm-up when there is no network, or on metered data with Data Saver on. */
fun warmUpAllowed(facts: WarmUpFacts): Boolean = facts.connected && !(facts.metered && facts.dataSaverOn)

/** After a failed warm-up the next one waits this long, so a bad connection is not hammered. */
const val WARM_UP_RETRY_AFTER_MS = 60_000L

/**
 * Lets one warm-up through per app start. A warm-up that is not allowed does not use up the turn. One that failed gives the
 * turn back, but only after [WARM_UP_RETRY_AFTER_MS].
 */
class WarmUpGate {
    private var started = false
    private var retryAtMs = 0L

    /** True once: the caller then does the warm-up. [nowMs] is any steady clock, in milliseconds. */
    fun tryStart(
        facts: WarmUpFacts,
        nowMs: Long = 0L,
    ): Boolean {
        if (started || nowMs < retryAtMs || !warmUpAllowed(facts)) return false
        started = true
        return true
    }

    /** The warm-up did not complete (it failed or was cancelled): give the turn back after the wait. */
    fun failed(nowMs: Long = 0L) {
        started = false
        retryAtMs = nowMs + WARM_UP_RETRY_AFTER_MS
    }
}
