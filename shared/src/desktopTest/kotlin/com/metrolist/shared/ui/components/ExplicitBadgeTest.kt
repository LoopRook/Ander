// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.badgeTint
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import kotlin.test.Test
import kotlin.test.assertEquals

/** T140: the explicit badge is drawn in the color it is given, else in the text color around it. */
class ExplicitBadgeTest {
    /** The colors of the badge's solid pixels. */
    private fun colors(content: @Composable () -> Unit): Set<Int> =
        ImageComposeScene(40, 40, Density(2f), content = content).use { scene ->
            // The icon's description is loaded from resources, so give it a few frames.
            repeat(5) { scene.render(it * 16_000_000L) }
            val pixels = scene.render(100_000_000L).toComposeImageBitmap().toPixelMap()
            (0 until 40)
                .flatMap { x -> (0 until 40).map { y -> pixels[x, y] } }
                .filter { it.alpha == 1f }
                .map { it.toArgb() }
                .toSet()
        }

    @Test
    fun takesTheGivenColor() {
        val drawn =
            colors {
                CompositionLocalProvider(LocalContentColor provides Color.Black) { ExplicitBadge(Modifier, tint = Color.Red) }
            }
        assertEquals(setOf(Color.Red.toArgb()), drawn)
    }

    @Test
    fun fallsBackToTheTextColor() {
        val drawn =
            colors {
                CompositionLocalProvider(LocalContentColor provides Color.Green) { ExplicitBadge() }
            }
        assertEquals(setOf(Color.Green.toArgb()), drawn)
    }

    @Test
    fun theHomeStylesMarkColorBeatsTheTextColor() {
        val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        val drawn =
            colors {
                CompositionLocalProvider(LocalHomeLook provides look, LocalContentColor provides Color.Green) { ExplicitBadge() }
            }
        assertEquals(setOf(look.badgeTint(liked = false).toArgb()), drawn)
    }

    @Test
    fun theGivenColorBeatsTheHomeStylesMarkColor() {
        val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        val drawn =
            colors {
                CompositionLocalProvider(LocalHomeLook provides look) { ExplicitBadge(Modifier, tint = Color.Red) }
            }
        assertEquals(setOf(Color.Red.toArgb()), drawn)
    }
}
