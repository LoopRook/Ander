// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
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
                scene.render(frame * 16_000_000L)
                val bitmap = Bitmap.makeFromImage(scene.render(frame * 16_000_000L + 8_000_000L))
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

    @Test
    fun withoutAStatusBarNothingFades() {
        assertTrue(column(0, 500).single().all { it == 0 })
    }
}
