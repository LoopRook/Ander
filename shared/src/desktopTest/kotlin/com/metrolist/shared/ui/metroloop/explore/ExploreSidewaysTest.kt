/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: how the Search page splits and how big it gets on a phone held sideways.
 */

package com.metrolist.shared.ui.metroloop.explore

import kotlin.test.Test
import kotlin.test.assertEquals

class ExploreSidewaysTest {
    @Test
    fun theMockupPhoneIsDrawnAsItIs() {
        assertEquals(1f, exploreSidewaysScale(795f, 411f), 0.01f)
        assertEquals(400f, exploreSidewaysLeft(795f), 0.01f)
    }

    @Test
    fun aLongerPhoneGetsRoomNotBiggerThingsAndANarrowOneShrinks() {
        assertEquals(1f, exploreSidewaysScale(950f, 411f), 0.01f)
        assertEquals(544f / 795f, exploreSidewaysScale(544f, 360f), 0.01f)
    }
}
