/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.library

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaylistAddSongTest {
    private fun onScreen(
        top: Float,
        bottom: Float,
        scrolledPast: Boolean = false,
    ) = isHeaderRowOnScreen(scrolledPast, top, bottom, viewTop = 100f, viewBottom = 1000f)

    @Test
    fun rowInViewOrPartlyInViewIsOnScreen() {
        assertTrue(onScreen(500f, 600f))
        assertTrue(onScreen(50f, 101f))
        assertTrue(onScreen(999f, 1100f))
    }

    @Test
    fun rowAboveOrBelowTheViewIsNot() {
        assertFalse(onScreen(0f, 100f))
        assertFalse(onScreen(1000f, 1100f))
    }

    @Test
    fun rowScrolledOutOfTheListIsNotEvenWithAStalePosition() {
        assertFalse(onScreen(500f, 600f, scrolledPast = true))
    }

    @Test
    fun unmeasuredRowCountsAsOnScreen() {
        assertTrue(onScreen(Float.NaN, Float.NaN))
    }
}
