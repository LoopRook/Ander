// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.android.ui.metroloop

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.os.Looper
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** T147: the resting poster never takes the controls away from someone who needs them on screen. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [29])
class SteadyControlsTest {
    private val generic = AccessibilityServiceInfo.FEEDBACK_GENERIC
    private val passwords = AccessibilityHelper(declaredTool = false, feedbackType = generic)

    @Test
    fun aScreenReaderOrAnotherToolKeepsTheControls() {
        assertTrue(needsSteadyControls(touchExploration = true, helpers = emptyList()))
        assertTrue(needsSteadyControls(false, listOf(AccessibilityHelper(declaredTool = true, feedbackType = generic))))
        assertTrue("a second service", needsSteadyControls(false, listOf(passwords, passwords.copy(declaredTool = true))))
        val speaks = AccessibilityHelper(declaredTool = false, feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN or generic)
        assertTrue("it speaks but does not call itself a tool", needsSteadyControls(false, listOf(speaks)))
    }

    @Test
    fun aPasswordManagerDoesNot() {
        assertFalse(needsSteadyControls(false, emptyList()))
        assertFalse(needsSteadyControls(false, listOf(passwords)))
    }

    @Test
    fun beforeAndroid12EveryServiceCounts() {
        // Voice Access gives generic feedback and asks for no keys, just like a password manager.
        assertTrue(needsSteadyControls(false, listOf(AccessibilityHelper(declaredTool = null, feedbackType = generic))))
    }

    @Test
    fun beforeAndroid13ASecondServiceIsNoticed() {
        val context = RuntimeEnvironment.getApplication()
        var looked = 0
        val stop = context.watchServiceSetting { looked++ }

        fun write() {
            val uri = Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            context.contentResolver.notifyChange(uri, null)
            shadowOf(Looper.getMainLooper()).idle()
        }
        write()
        assertEquals("at once", 1, looked)
        shadowOf(Looper.getMainLooper()).idleFor(6, TimeUnit.SECONDS)
        assertEquals("and again when the service has started", 3, looked)
        write()
        stop()
        shadowOf(Looper.getMainLooper()).idleFor(6, TimeUnit.SECONDS)
        write()
        assertEquals("nothing after the player left", 4, looked)
    }
}
