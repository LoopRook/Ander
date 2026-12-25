// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.android.ui.metroloop

import android.accessibilityservice.AccessibilityServiceInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T147: the resting poster never takes the controls away from someone who needs them on screen. */
class SteadyControlsTest {
    private val generic = AccessibilityServiceInfo.FEEDBACK_GENERIC

    @Test
    fun aScreenReaderOrAnotherToolKeepsTheControls() {
        assertTrue(needsSteadyControls(touchExploration = true, helpers = emptyList()))
        assertTrue(needsSteadyControls(false, listOf(AccessibilityHelper(declaredTool = true, feedbackType = generic, flags = 0))))
    }

    @Test
    fun aPasswordManagerDoesNot() {
        assertFalse(needsSteadyControls(false, emptyList()))
        assertFalse(needsSteadyControls(false, listOf(AccessibilityHelper(declaredTool = false, feedbackType = generic, flags = 0))))
        assertFalse(needsSteadyControls(false, listOf(AccessibilityHelper(declaredTool = null, feedbackType = generic, flags = 0))))
    }

    @Test
    fun beforeAndroid12SpeechAndButtonReadersCount() {
        val speaks = AccessibilityHelper(null, AccessibilityServiceInfo.FEEDBACK_SPOKEN or generic, 0)
        val switches = AccessibilityHelper(null, generic, AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS)
        assertTrue(needsSteadyControls(false, listOf(speaks)))
        assertTrue(needsSteadyControls(false, listOf(switches)))
    }
}
