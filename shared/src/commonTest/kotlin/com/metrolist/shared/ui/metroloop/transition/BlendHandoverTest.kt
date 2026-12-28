// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.transition

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** T158: a blend lasts until the player shows the new song. */
class BlendHandoverTest {
    private fun BlendHandover.then(
        displayed: String,
        nextUrl: String? = null,
        blendedIn: Boolean = false,
    ) = nextBlendHandover(this, displayed, nextUrl, isMix = false, blendedIn = blendedIn)

    private val blended = BlendHandover().then("A").then("A", "b").then("A", "b", blendedIn = true)

    @Test
    fun aFinishedBlendIsHeldUntilThePlayerShowsTheNewSong() {
        val held = blended.then("A", blendedIn = true)
        assertTrue(held.held)
        assertEquals("b", held.nextUrl)
        assertTrue(held.then("A", blendedIn = true).held)
        val shown = held.then("B", blendedIn = true)
        assertFalse(shown.held)
        assertNull(shown.nextUrl)
        assertTrue(shown.landed)
        assertTrue(shown.then("B", blendedIn = true).landed)
    }

    @Test
    fun aCancelledBlendIsLetGoAtOnce() {
        val cancelled = blended.then("A")
        assertFalse(cancelled.held)
        assertNull(cancelled.nextUrl)
        assertFalse(cancelled.then("B").landed)
    }

    @Test
    fun aHoldThatRunsOutDoesNotComeBack() {
        // The caller stops counting the blend as blended in when the wait is over.
        val released = blended.then("A", blendedIn = true).then("A", blendedIn = false)
        assertNull(released.nextUrl)
        assertFalse(released.then("A", blendedIn = true).held)
    }

    @Test
    fun aSkipAfterAnOldBlendIsNoLanding() {
        // The engine keeps reporting a finished blend until the next one starts.
        val second = blended.then("A", blendedIn = true).then("B", blendedIn = true).then("B", blendedIn = true)
        assertFalse(second.then("C", blendedIn = true).landed)
    }

    @Test
    fun theStillCoverIsWholeSoonAfterAMovingOneStartsToLeave() {
        assertEquals(0f, posterAlphaInBlend(resting = 0f, leaving = 0f))
        assertEquals(1f, posterAlphaInBlend(resting = 0f, leaving = 0.1f))
        assertEquals(1f, posterAlphaInBlend(resting = 1f, leaving = 0f))
    }
}
