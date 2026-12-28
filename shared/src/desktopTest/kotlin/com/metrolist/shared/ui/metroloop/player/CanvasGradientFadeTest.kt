// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LyricsContrastScrim
import com.metrolist.shared.ui.player.LyricsPlayerBackground
import com.metrolist.shared.ui.player.PlayerGradientBackground
import com.metrolist.shared.ui.player.playerGradientStops
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T156: when the canvas brings its own colors, the gradient behind the player fades to them over half a second. */
class CanvasGradientFadeTest {
    @BeforeTest
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun tearDown() = Settings.replaceSharedForTest(null)

    private val fromCover = List(3) { Color.Black }
    private val fromCanvas = List(3) { Color.White }

    /** How bright the middle of the picture is, frame by frame: one second, the colors change after the second frame. */
    private fun brightness(content: @Composable (List<Color>) -> Unit): List<Int> {
        val colors = mutableStateOf(fromCover)
        return ImageComposeScene(20, 200, Density(1f)) { content(colors.value) }.use { scene ->
            List(60) { frame ->
                if (frame == 2) colors.value = fromCanvas
                Bitmap.makeFromImage(scene.render(frame * 16_000_000L)).getColor(10, 100) and 0xFF
            }
        }
    }

    private fun assertFades(frames: List<Int>) {
        val steps = frames.zipWithNext { before, after -> abs(after - before) }
        val whole = abs(frames.last() - frames.first())
        assertTrue(whole > 60, "the colors do change: $frames")
        assertTrue(steps.max() <= whole / 8, "no jump: $frames")
        assertEquals(1, frames.takeLast(20).distinct().size, "it comes to rest: $frames")
    }

    @Test
    fun theGradientFadesToTheColorsOfTheCanvas() = assertFades(brightness { PlayerGradientBackground(it, animate = false) })

    @Test
    fun theGradientBehindLyricsFadesToo() =
        assertFades(
            brightness {
                LyricsPlayerBackground(PlayerBackgroundStyle.GRADIENT, null, Color.Black, playerGradientStops(it), alpha = 1f)
            },
        )

    @Test
    fun theShadeThatKeepsLyricsReadableFadesWithIt() =
        assertFades(
            brightness {
                Box(Modifier.fillMaxSize().background(Color.White)) { LyricsContrastScrim(backgroundColors = it) }
            },
        )
}
