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
import kotlin.test.Test
import kotlin.test.assertEquals

/** T140: the explicit badge is drawn in the colour it is given, else in the text colour around it. */
class ExplicitBadgeTest {
    /** The colours of the badge's solid pixels. */
    private fun colours(content: @Composable () -> Unit): Set<Int> =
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
    fun takesTheGivenColour() {
        val drawn =
            colours {
                CompositionLocalProvider(LocalContentColor provides Color.Black) { ExplicitBadge(Modifier, tint = Color.Red) }
            }
        assertEquals(setOf(Color.Red.toArgb()), drawn)
    }

    @Test
    fun fallsBackToTheTextColour() {
        val drawn =
            colours {
                CompositionLocalProvider(LocalContentColor provides Color.Green) { ExplicitBadge() }
            }
        assertEquals(setOf(Color.Green.toArgb()), drawn)
    }
}
