/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: the pure two-speed parallax of style A's "New this week" (research/style-a-measurements.md section 5).
 */

package com.metrolist.shared.ui.metroloop.home.a

import kotlin.test.Test
import kotlin.test.assertEquals

class NewALayoutTest {
    @Test
    fun atRestPicturesSitStillAndCaptionsStepRight() {
        assertEquals(listOf(0f, -20f, -40f, -60f), (0..3).map { newPictureShift(it, 0f) })
        assertEquals(listOf(0f, 46f, 92f, 138f), (0..3).map { newCaptionShift(it, 0f) })
    }

    @Test
    fun halfWayTheTwoSpeedsSplitEvenlyAroundTheFinger() {
        // Half a pitch (169) between slab 0 and slab 1.
        assertEquals(10f, newPictureShift(0, NEW_A_PITCH / 2f))
        assertEquals(-10f, newPictureShift(1, NEW_A_PITCH / 2f))
        assertEquals(-23f, newCaptionShift(0, NEW_A_PITCH / 2f))
        assertEquals(23f, newCaptionShift(1, NEW_A_PITCH / 2f))
    }

    @Test
    fun theGiantWordsLineUpOneWordAtEachStep() {
        val starts = listOf(0f, 206.4f, 358.4f)
        assertEquals(0f, newGiantOffset(0f, starts), 0.001f)
        assertEquals(-206.4f, newGiantOffset(NEW_A_PITCH, starts), 0.001f)
        assertEquals(-358.4f, newGiantOffset(NEW_A_PITCH * 2f, starts), 0.001f)
        // Between two steps it slides at the words' own speed, not the cards'.
        assertEquals(-103.2f, newGiantOffset(NEW_A_PITCH / 2f, starts), 0.001f)
    }

    @Test
    fun theWordsStopAtTheFirstAndLastStep() {
        val starts = listOf(0f, 206.4f, 358.4f)
        assertEquals(0f, newGiantOffset(-40f, starts), 0.001f)
        assertEquals(-358.4f, newGiantOffset(NEW_A_PITCH * 5f, starts), 0.001f)
        assertEquals(0f, newGiantOffset(0f, emptyList()), 0.001f)
        assertEquals(0f, newGiantOffset(0f, listOf(12f)), 0.001f)
    }
}
