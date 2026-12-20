// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.metrolist.shared.ui.metroloop.home.b.HomeBRoom
import com.metrolist.shared.ui.metroloop.home.b.drawBackdrop
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A black page on a white background, with a status bar of 40. */
class ClockFadeTest {
    private fun column(
        statusBar: Int,
        vararg scrolls: Int,
    ): List<List<Int>> {
        val scrolled = mutableIntStateOf(0)
        return ImageComposeScene(20, 200, Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                Box(Modifier.fillMaxSize().fadeUnderClock(statusBar.dp) { scrolled.intValue }.background(Color.Black))
            }
        }.use { scene ->
            scrolls.mapIndexed { frame, value ->
                scrolled.intValue = value
                val bitmap = Bitmap.makeFromImage(scene.render(frame * 16_000_000L))
                List(200) { y -> bitmap.getColor(10, y) and 0xFF }
            }
        }
    }

    @Test
    fun aPageAtItsTopIsUntouchedAndAScrolledOneClearsTheClock() {
        val (top, scrolled, back) = column(40, 0, 500, 0)
        assertTrue(top.all { it == 0 })
        assertTrue((0..26).all { scrolled[it] >= 253 }, "${scrolled.take(60)}")
        assertTrue((54 until 200).all { scrolled[it] == 0 }, "${scrolled.drop(50).take(20)}")
        assertTrue(scrolled.zipWithNext().all { (above, below) -> above >= below && above - below <= 25 }, "${scrolled.take(60)}")
        assertEquals(top, back)
    }

    @Test
    fun theFadeComesInWithTheFirstScrolling() {
        val (some, more) = column(40, 6, 18)
        assertTrue(some[5] in 50..80 && more[5] in 175..205, "${some[5]}, ${more[5]}")
    }

    /** A card on a scrolled page that fades by its own layer, with nothing else on the page changing. */
    @Test
    fun whatMovesOnAScrolledPageStillReachesTheScreen() {
        val shown = mutableFloatStateOf(1f)
        ImageComposeScene(20, 200, Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                Box(Modifier.fillMaxSize().fadeUnderClock(40.dp) { 500 }) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.floatValue }.background(Color.Black))
                }
            }
        }.use { scene ->
            fun at150(time: Long) = Bitmap.makeFromImage(scene.render(time)).getColor(10, 150) and 0xFF
            assertEquals(0, at150(0L))
            shown.floatValue = 0f
            assertEquals(255, at150(16_000_000L))
        }
    }

    /** Slate's background: a gradient page that is moved by scrolling, over the deep colour. */
    @Test
    fun theStandingBackgroundMovesExactlyWithThePage() {
        val black = HomeBRoom(Color.Black, Color.Black, Color.Black, Color.Black)
        val scrolled = mutableIntStateOf(0)
        ImageComposeScene(20, 200, Density(1f)) {
            val stripes: DrawScope.(HomeBRoom) -> Unit = {
                for (row in 0 until 30) drawRect(Color(row * 8, row * 8, row * 8), Offset(0f, row * 10f), Size(20f, 10f))
            }
            Box(Modifier.fillMaxSize().drawBackdrop({ black }, 300f, { scrolled.intValue }, stripes))
        }.use { scene ->
            for ((frame, scroll) in listOf(0, 57, 250, 0).withIndex()) {
                scrolled.intValue = scroll
                val bitmap = Bitmap.makeFromImage(scene.render(frame * 16_000_000L))
                for (y in 0 until 200) {
                    val row = (y + scroll) / 10
                    assertEquals(if (row < 30) row * 8 else 0, bitmap.getColor(10, y) and 0xFF, "scroll $scroll, y $y")
                }
            }
        }
    }

    @Test
    fun withoutAStatusBarNothingFades() {
        assertTrue(column(0, 500).single().all { it == 0 })
    }
}
