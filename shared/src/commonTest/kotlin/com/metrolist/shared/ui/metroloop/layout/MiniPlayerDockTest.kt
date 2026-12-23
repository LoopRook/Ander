/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.layout

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MiniPlayerDockTest {
    @Test
    fun onlyALowWideTouchWindowDocksIt() {
        assertTrue(miniPlayerDocks(touch = true, windowWidth = 891.dp, windowHeight = 411.dp), "a phone held sideways")
        assertTrue(miniPlayerDocks(touch = true, windowWidth = 1280.dp, windowHeight = 390.dp), "a tablet's low split window")
        assertFalse(miniPlayerDocks(touch = true, windowWidth = 411.dp, windowHeight = 891.dp), "a phone held upright")
        assertFalse(miniPlayerDocks(touch = true, windowWidth = 411.dp, windowHeight = 400.dp), "half of an upright phone")
        assertFalse(miniPlayerDocks(touch = true, windowWidth = 1280.dp, windowHeight = 800.dp), "a whole tablet")
        assertFalse(miniPlayerDocks(touch = false, windowWidth = 891.dp, windowHeight = 411.dp), "a TV, a car or a desk")
    }

    @Test
    fun theCardTakesUnderHalfTheWindowButStaysUsable() {
        assertEquals(400.95f, miniPlayerDockWidth(891.dp, 750.dp).value, 0.01f)
        assertEquals(360.dp, miniPlayerDockWidth(640.dp, 500.dp))
        assertEquals(480.dp, miniPlayerDockWidth(1280.dp, 1100.dp))
        assertEquals(300.dp, miniPlayerDockWidth(640.dp, 300.dp), "never wider than the room there is")
    }

    @Test
    fun aPaneBesideTheCardNeedsNoRoomForIt() {
        val card = 1000f..1800f
        assertEquals(24.dp, paneBottomInset(200f, 1000f, card, full = 94.dp, clear = 24.dp))
        assertEquals(24.dp, paneBottomInset(1800f, 2000f, card, full = 94.dp, clear = 24.dp), "right to left")
        assertEquals(94.dp, paneBottomInset(200f, 1001f, card, full = 94.dp, clear = 24.dp), "partly under it")
        assertEquals(94.dp, paneBottomInset(0f, 0f, card, full = 94.dp, clear = 24.dp), "not placed yet")
        assertEquals(94.dp, paneBottomInset(200f, 900f, null, full = 94.dp, clear = 24.dp), "no card on screen")
    }
}
