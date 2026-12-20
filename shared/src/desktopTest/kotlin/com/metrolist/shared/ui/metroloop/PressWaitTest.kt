// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Bitmap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PressWaitTest {
    @Test
    fun theLastPressIsTheOneThatWaits() =
        runTest {
            val first = CompletableDeferred<Unit>()
            val second = CompletableDeferred<Unit>()
            launch { PressWaits.hold("a") { first.await() } }
            runCurrent()
            assertEquals("a", PressWaits.key)
            launch { PressWaits.hold("b") { second.await() } }
            runCurrent()
            first.complete(Unit)
            runCurrent()
            assertEquals("b", PressWaits.key)
            second.complete(Unit)
            runCurrent()
            assertNull(PressWaits.key)
        }

    @Test
    fun aPressThatIsCancelledOrFailsStopsWaiting() =
        runTest {
            val job = launch { PressWaits.hold("a") { CompletableDeferred<Unit>().await() } }
            runCurrent()
            job.cancel()
            runCurrent()
            assertNull(PressWaits.key)
            runCatching { PressWaits.hold("b") { error("down") } }
            assertNull(PressWaits.key)
        }

    @Test
    fun bothMovesStartAndEndAtRestWithoutAJump() {
        for (move in listOf(::bounceAt, ::liftAt)) {
            val path = (0..1000).map { move(it / 1000f) }
            assertEquals(0f, path.first(), 0.001f)
            assertEquals(0f, path.last(), 0.001f)
            assertEquals(1f, path.max(), 0.001f)
            assertTrue(path.zipWithNext().all { (a, b) -> abs(a - b) < 0.02f })
        }
        assertTrue((0..1000).all { liftAt(it / 1000f) >= 0f }, "Slate never goes into the wall")
    }

    @Test
    fun aButtonMovesMoreThanAPictureForItsSize() {
        assertEquals(0.1f, pressGrowth(48f))
        assertEquals(8f, pressGrowth(360f) * 360f, 0.01f)
        assertEquals(0f, pressGrowth(0f))
    }

    /** How wide a black square of 100 is drawn, frame by frame. */
    private fun widths(
        animationsOn: Boolean,
        slate: Boolean = false,
    ): Triple<List<Int>, List<Int>, List<Int>> {
        val waiting = mutableStateOf(false)
        return ImageComposeScene(160, 160, Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                Box(
                    Modifier
                        .offset(30.dp, 30.dp)
                        .movesWhileWaiting(waiting.value, slate, animationsOn)
                        .size(100.dp)
                        .background(Color.Black),
                )
            }
        }.use { scene ->
            var time = 0L

            fun frames(count: Int) =
                List(count) {
                    time += 16_000_000L
                    val bitmap = Bitmap.makeFromImage(scene.render(time))
                    (0 until 160).count { x -> bitmap.getColor(x, 80) and 0xFF < 60 }
                }
            frames(3)
            waiting.value = true
            val quick = frames(3)
            // The wait before it moves is real time.
            Thread.sleep(400)
            val moving = frames(70)
            waiting.value = false
            Triple(quick, moving, frames(30).takeLast(5))
        }
    }

    @Test
    fun nothingMovesAtFirstThenItMovesAndThenItRests() {
        for (slate in listOf(false, true)) {
            val (quick, moving, after) = widths(animationsOn = true, slate = slate)
            assertTrue(quick.all { it == 100 }, "$quick")
            assertTrue(moving.max() in 103..110, "$moving")
            assertTrue(after.all { it == 100 }, "$after")
        }
    }

    @Test
    fun withAnimationsOffItFadesAndStaysStill() {
        val (quick, moving, after) = widths(animationsOn = false)
        assertTrue(quick.all { it == 100 }, "$quick")
        // Faded black is no longer dark enough to count.
        assertTrue(moving.takeLast(10).all { it == 0 }, "$moving")
        assertTrue(after.all { it == 100 }, "$after")
    }
}
