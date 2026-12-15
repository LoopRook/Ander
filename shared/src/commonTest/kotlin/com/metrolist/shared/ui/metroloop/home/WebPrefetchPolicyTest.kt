/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T86: the pure Data Saver decision used by the Android prefetch guard.
 */

package com.metrolist.shared.ui.metroloop.home

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WebPrefetchPolicyTest {
    @Test
    fun dataSaverOffAllowsAMeteredPrefetch() {
        assertTrue(webPrefetchAllowed(dataSaverOn = false, metered = true))
    }

    @Test
    fun dataSaverOnRefusesAMeteredPrefetch() {
        assertFalse(webPrefetchAllowed(dataSaverOn = true, metered = true))
    }

    @Test
    fun dataSaverOnAllowsAnUnmeteredPrefetch() {
        assertTrue(webPrefetchAllowed(dataSaverOn = true, metered = false))
    }

    @Test
    fun dataSaverOffAllowsAnUnmeteredPrefetch() {
        assertTrue(webPrefetchAllowed(dataSaverOn = false, metered = false))
    }
}
