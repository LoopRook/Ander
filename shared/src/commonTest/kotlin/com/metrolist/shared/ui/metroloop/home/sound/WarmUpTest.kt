/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: when a warm-up may run.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WarmUpTest {
    private val wifi = WarmUpFacts(connected = true, metered = false, dataSaverOn = false)

    @Test
    fun onWifiItRunsOnce() {
        val gate = WarmUpGate()
        assertTrue(gate.tryStart(wifi))
        assertFalse(gate.tryStart(wifi))
    }

    @Test
    fun noNetworkMeansNoWarmUp() {
        assertFalse(warmUpAllowed(WarmUpFacts(connected = false, metered = false, dataSaverOn = false)))
    }

    @Test
    fun meteredDataWithDataSaverOnMeansNoWarmUp() {
        assertFalse(warmUpAllowed(WarmUpFacts(connected = true, metered = true, dataSaverOn = true)))
    }

    @Test
    fun meteredDataWithDataSaverOffOrDataSaverOnWifiIsAllowed() {
        assertTrue(warmUpAllowed(WarmUpFacts(connected = true, metered = true, dataSaverOn = false)))
        assertTrue(warmUpAllowed(WarmUpFacts(connected = true, metered = false, dataSaverOn = true)))
    }

    @Test
    fun aRefusedWarmUpDoesNotUseUpTheTurn() {
        val gate = WarmUpGate()
        assertFalse(gate.tryStart(WarmUpFacts(connected = true, metered = true, dataSaverOn = true)))
        assertTrue(gate.tryStart(wifi))
    }

    @Test
    fun aFailedWarmUpGivesTheTurnBackOnlyAfterTheWait() {
        val gate = WarmUpGate()
        assertTrue(gate.tryStart(wifi, nowMs = 1_000))
        gate.failed(nowMs = 2_000)
        assertFalse(gate.tryStart(wifi, nowMs = 2_000 + WARM_UP_RETRY_AFTER_MS - 1))
        assertTrue(gate.tryStart(wifi, nowMs = 2_000 + WARM_UP_RETRY_AFTER_MS))
        assertFalse(gate.tryStart(wifi, nowMs = 999_999_999))
    }
}
