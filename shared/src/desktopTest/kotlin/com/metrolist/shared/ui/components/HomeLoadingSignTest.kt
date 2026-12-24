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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** T140: a quick load draws nothing; a slow one draws the sign. */
class HomeLoadingSignTest {
    @Test
    fun appearsOnlyAfterTheDelay() {
        val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        val page = ImageComposeScene(400, 400, Density(1f)) { MaterialTheme { HomeLoadingSign(look, 1f, animationsOn = false) } }
        page.use { scene ->
            fun alpha(atMs: Long) =
                scene
                    .render(atMs * 1_000_000L)
                    .toComposeImageBitmap()
                    .toPixelMap()[200, 150]
                    .alpha
            assertEquals(0f, alpha(0))
            Thread.sleep(1_000)
            // A few frames: one to take the new state, one to draw it.
            repeat(3) { scene.render((1_000 + it * 16) * 1_000_000L) }
            assertNotEquals(0f, alpha(1_100))
        }
    }
}
