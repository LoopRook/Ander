// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** T140: a quick load draws nothing; a slow one draws the sign. */
class HomeLoadingSignTest {
    @Test
    fun appearsOnlyAfterTheDelay() {
        val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        // The scene's effects run on the test clock, so the delay is stepped through without waiting.
        val clock = StandardTestDispatcher()
        val page =
            ImageComposeScene(400, 400, Density(1f), coroutineContext = clock) {
                MaterialTheme { HomeLoadingSign(look, 1f, animationsOn = false) }
            }
        page.use { scene ->
            var frame = 0L

            fun alphaAfter(ms: Long): Float {
                clock.scheduler.advanceTimeBy(ms)
                clock.scheduler.runCurrent()
                // One frame to take the new state, one to draw it.
                scene.render(++frame * 16_000_000L)
                clock.scheduler.runCurrent()
                return scene
                    .render(++frame * 16_000_000L)
                    .toComposeImageBitmap()
                    .toPixelMap()[200, 150]
                    .alpha
            }
            assertEquals(0f, alphaAfter(0))
            assertEquals(0f, alphaAfter(200))
            assertNotEquals(0f, alphaAfter(200))
        }
    }
}
