// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T147: the wait, the first tap and the words of the resting poster, on the test clock. */
class RestingPosterTest {
    private val red = Color(0xFFE4354A)

    private inner class Player(
        motion: Boolean = false,
        look: RestingLook = muralResting(null),
        title: String = "Harbour Lights Out",
        timed: Boolean = true,
        fontScale: Float = 1f,
    ) : AutoCloseable {
        val state = RestingPosterState()
        val allowed = mutableStateOf(true)
        val present = mutableStateOf(true)
        val song = mutableStateOf("one")
        var pressed = 0
        private val clock = StandardTestDispatcher()
        private var frame = 0L
        val scene =
            ImageComposeScene(WIDTH, HEIGHT, Density(1f, fontScale), coroutineContext = clock) {
                MaterialTheme {
                    state.Run(allowed.value, present.value, song.value, motion)
                    Box(Modifier.fillMaxSize().background(Color.Black).then(state.watch)) {
                        Box(Modifier.fillMaxSize().clickable { pressed++ })
                        RestingPoster(
                            state = state,
                            look = look,
                            words = RestingWords(title, "Night Ferry", coverUrl = null, timed = timed),
                            contentColor = Color.White,
                            coverInset = 37.dp,
                            deckInset = 0.dp,
                            songProgress = { 0.5f },
                            secondsLeft = { 69L },
                        )
                    }
                }
            }

        fun after(ms: Long): PixelMap {
            clock.scheduler.advanceTimeBy(ms)
            clock.scheduler.runCurrent()
            lateinit var pixels: PixelMap
            repeat(3) {
                pixels = scene.render(++frame * 16_000_000L).toComposeImageBitmap().toPixelMap()
                clock.scheduler.runCurrent()
            }
            return pixels
        }

        fun finger(type: PointerEventType) {
            scene.sendPointerEvent(type, Offset(600f, 200f), type = PointerType.Touch)
            after(0)
        }

        override fun close() = scene.close()
    }

    /** Rows of the words' half with something bright in them, as unbroken runs. */
    private fun PixelMap.lines(): List<IntRange> {
        val rows = (0 until HEIGHT).filter { y -> (TEXT_START until WIDTH).any { x -> this[x, y].let { it.red + it.green > 0.5f } } }
        val runs = mutableListOf<IntRange>()
        for (y in rows) if (runs.isNotEmpty() && runs.last().last == y - 1) runs += runs.removeLast().first..y else runs += y..y
        return runs
    }

    private fun PixelMap.right(): Int =
        (WIDTH - 1 downTo 0).firstOrNull { x -> (0 until HEIGHT).any { y -> this[x, y].let { it.red + it.green > 0.5f } } } ?: -1

    @Test
    fun itComesAfterFifteenSecondsAndTheFirstTapOnlyWakes() {
        Player().use { player ->
            assertTrue(player.after(0).lines().isEmpty())
            player.after(14_900)
            assertFalse(player.state.resting)
            assertTrue(player.after(200).lines().isNotEmpty())
            assertTrue(player.state.resting)

            player.finger(PointerEventType.Press)
            assertFalse(player.state.resting)
            assertTrue(player.state.blocksTouch, "the finger is still down")
            player.finger(PointerEventType.Release)
            assertEquals(0, player.pressed, "the button underneath")
            assertTrue(player.after(0).lines().isEmpty())

            player.finger(PointerEventType.Press)
            player.finger(PointerEventType.Release)
            assertEquals(1, player.pressed, "the next tap is an ordinary one")
        }
    }

    @Test
    fun aTouchAHeldFingerAndANewSongStartTheWaitAgain() {
        Player().use { player ->
            player.after(10_000)
            player.finger(PointerEventType.Press)
            player.after(60_000)
            assertFalse(player.state.resting, "a finger rests on the seek bar")
            player.finger(PointerEventType.Release)
            player.after(14_000)
            player.song.value = "two"
            player.after(0)
            player.after(14_000)
            assertFalse(player.state.resting)
            player.after(1_100)
            assertTrue(player.state.resting)
            player.song.value = "three"
            player.after(0)
            assertFalse(player.state.resting, "a new song brings the controls back")
        }
    }

    @Test
    fun aPauseOrTurningThePhoneEndsItAndTheControlsAreThere() {
        Player().use { player ->
            player.after(15_100)
            assertEquals(0f, restingControlsAlpha(player.state.progress.value))
            player.allowed.value = false
            player.after(0)
            assertEquals(1f, restingControlsAlpha(player.state.progress.value))
            player.after(60_000)
            assertFalse(player.state.resting)
        }
        Player(motion = true).use { player ->
            player.after(15_100)
            repeat(80) { player.after(16) }
            assertEquals(1f, player.state.progress.value)
            player.allowed.value = false
            player.present.value = false
            player.after(0)
            assertEquals(0f, player.state.progress.value, "upright at once, animations or not")
        }
    }

    @Test
    fun theTitleIsAsLargeAsTwoLinesAllowAndStaysInTheWindow() {
        val titles = listOf("Tide", "Harbour Lights Out", "The Long and Winding Story of a Lighthouse Keeper", "Unverwechselbarkeiten")
        for (title in titles) {
            for (fontScale in listOf(1f, 2f)) {
                for (look in listOf(muralResting(null), slateResting(red))) {
                    Player(look = look, title = title, fontScale = fontScale).use { player ->
                        val page = player.after(15_100)
                        val lines = page.lines()
                        val at = "$title at $fontScale"
                        assertTrue(lines.first().first >= 16 && lines.last().last <= HEIGHT - 16, "$at: $lines")
                        assertTrue(page.right() <= WIDTH - 24, "$at reaches ${page.right()}")
                    }
                }
            }
        }
    }

    @Test
    fun slatesProgressIsTheAccentAndALiveStreamHasNone() {
        fun reds(page: PixelMap) = (0 until HEIGHT).sumOf { y -> (0 until WIDTH).count { x -> page[x, y] == red } }
        Player(look = slateResting(red)).use { player ->
            val drawn = reds(player.after(15_100))
            assertTrue(drawn in 380..650, "half of a 402 wide line, 3 high: $drawn")
        }
        Player(look = slateResting(red), timed = false).use { assertEquals(0, reds(it.after(15_100))) }
    }

    private companion object {
        const val WIDTH = 851
        const val HEIGHT = 393
        const val TEXT_START = 400
    }
}
