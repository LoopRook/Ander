// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.android.ui.metroloop

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** T148: the recap keeps the screen on while its story plays, and no longer. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class RecapStaysAwakeTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

    private fun View.asksForTheScreen(): Boolean =
        keepScreenOn || (this is ViewGroup && (0 until childCount).any { getChildAt(it).asksForTheScreen() })

    private fun screenStaysOn(): Boolean {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        return activity.window.decorView.asksForTheScreen()
    }

    @Test
    fun theScreenStaysOnOnlyWhileTheStoryPlays() {
        var open by mutableStateOf(true)
        var awake by mutableStateOf(false)
        activity.setContent { if (open) RecapStaysAwake(awake) }
        assertEquals(false, screenStaysOn())
        awake = true
        assertEquals(true, screenStaysOn())
        awake = false
        assertEquals(false, screenStaysOn())
        awake = true
        assertEquals(true, screenStaysOn())
        open = false
        assertEquals(false, screenStaysOn())
    }
}
