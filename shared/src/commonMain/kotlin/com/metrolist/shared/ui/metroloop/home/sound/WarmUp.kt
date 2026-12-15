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

/**
 * Lets one warm-up through per app start. A warm-up that is not allowed (or that failed, see [failed]) does not use up
 * the turn, so a later call on Wi-Fi can still do it.
 */
class WarmUpGate {
    private var started = false

    /** True once: the caller then does the warm-up. */
    fun tryStart(facts: WarmUpFacts): Boolean {
        if (started || !warmUpAllowed(facts)) return false
        started = true
        return true
    }

    /** The warm-up did not complete: give the turn back. */
    fun failed() {
        started = false
    }
}
