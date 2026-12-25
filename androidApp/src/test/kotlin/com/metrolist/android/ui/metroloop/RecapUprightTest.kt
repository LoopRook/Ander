// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.android.ui.metroloop

import android.app.Activity
import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** T136: the recap holds the screen upright and then gives back what was there. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class RecapUprightTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    private fun staysUprightAndGoesBackTo(before: Int) {
        activity.requestedOrientation = before
        val unlock = activity.lockUpright()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
        unlock()
        assertEquals(before, activity.requestedOrientation)
    }

    @Test
    fun aScreenThatTurnsFreelyTurnsAgainAfterTheStory() = staysUprightAndGoesBackTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)

    @Test
    fun aScreenThatWasHeldSidewaysIsHeldSidewaysAgain() = staysUprightAndGoesBackTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)

    /** Play on Top songs makes the player, which used to free the screen whatever had locked it. */
    @Test
    fun aPlayerThatStartsInsideTheStoryLeavesItUpright() {
        activity.lockUpright()
        activity.holdSideways(false)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
    }

    @Test
    fun aVideoInsideTheStoryGoesBackToUpright() {
        val unlock = activity.lockUpright()
        repeat(2) { activity.holdSideways(true) }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, activity.requestedOrientation)
        activity.holdSideways(false)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
        unlock()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }

    @Test
    fun aStoryThatEndsUnderAVideoLeavesNothingBehind() {
        val unlock = activity.lockUpright()
        activity.holdSideways(true)
        unlock()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, activity.requestedOrientation)
        activity.holdSideways(false)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }

    @Test
    fun aVideoStillTurnsTheScreenAndFreesItAgain() {
        activity.holdSideways(true)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, activity.requestedOrientation)
        activity.holdSideways(false)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }
}
