// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.use
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.ui.player.LocalPlayerTrackArtwork
import com.metrolist.shared.ui.player.PlayerTrackArtwork
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T147: the wait, the first tap and the words of the resting poster, on the test clock. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class RestingPosterTest {
    private val red = Color(0xFFE4354A)

    private inner class Player(
        motion: Boolean = false,
        look: RestingLook = muralResting(null),
        title: String = "Harbour Lights Out",
        timed: Boolean = true,
        fontScale: Float = 1f,
        cover: ImageBitmap? = null,
    ) : AutoCloseable {
        val state = RestingPosterState()
        val allowed = mutableStateOf(true)
        val present = mutableStateOf(true)
        val song = mutableStateOf("one")
        var pressed = 0
        private val clock = StandardTestDispatcher()
        private var frame = 0L
        private val button = FocusRequester()
        val scene =
            ImageComposeScene(WIDTH, HEIGHT, Density(1f, fontScale), coroutineContext = clock) {
                MaterialTheme {
                    state.Run(allowed.value, present.value, song.value, motion)
                    val first = song.value == "one"
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .then(state.watch)
                            .onPreviewKeyEvent(state::onKey),
                    ) {
                        Box(Modifier.fillMaxSize().focusRequester(button).clickable { pressed++ })
                        LaunchedEffect(Unit) { button.requestFocus() }
                        CompositionLocalProvider(LocalPlayerTrackArtwork provides PlayerTrackArtwork("cover", bitmap = cover)) {
                            RestingPoster(
                                state = state,
                                look = look,
                                words =
                                    RestingWords(
                                        key = song.value,
                                        title = if (first) title else "Tide",
                                        artist = "Night Ferry",
                                        coverUrl = "cover".takeIf { cover != null },
                                        timed = timed,
                                    ),
                                contentColor = Color.White,
                                coverInset = 37.dp,
                                deckInset = 0.dp,
                                songProgress = { if (first) 0.5f else 0.02f },
                                secondsLeft = { if (first) 69L else 200L },
                            )
                        }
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

        /** Each finger is down or up; the first event of a finger that is down is its press. */
        fun fingers(
            type: PointerEventType,
            vararg down: Boolean,
        ) {
            val pointers =
                down.mapIndexed { i, pressed ->
                    ComposeScenePointer(PointerId(i.toLong()), Offset(500f + 100f * i, 200f), pressed, PointerType.Touch)
                }
            scene.sendPointerEvent(type, pointers)
            after(0)
        }

        fun key(
            key: Key,
            type: KeyEventType,
        ) {
            scene.sendKeyEvent(KeyEvent(key, type))
            after(0)
        }

        /** The names of what a tool could press on the poster. */
        fun wakeActions(): List<SemanticsNode> {
            fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }
            return scene.semanticsOwners
                .flatMap { it.rootSemanticsNode.all() }
                .filter { it.config.getOrNull(SemanticsActions.OnClick)?.label != null }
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

    /** The longest bright stretch in a row of the words' half: the played part of the line, longer than any letter. */
    private fun PixelMap.played(): Int =
        (0 until HEIGHT).maxOf { y ->
            var run = 0
            (TEXT_START until WIDTH).maxOf { x ->
                run = if (this[x, y].red > 0.55f) run + 1 else 0
                run
            }
        }

    @Test
    fun aHeldKeyOnlyWakes() {
        Player().use { player ->
            player.after(15_100)
            player.key(Key.Enter, KeyEventType.KeyDown)
            assertFalse(player.state.resting)
            player.key(Key.Enter, KeyEventType.KeyDown)
            player.key(Key.Enter, KeyEventType.KeyUp)
            assertEquals(0, player.pressed, "the button underneath, by the repeat or the release")

            player.key(Key.Enter, KeyEventType.KeyDown)
            player.key(Key.Enter, KeyEventType.KeyUp)
            assertEquals(1, player.pressed, "the next press is an ordinary one")
        }
    }

    @Test
    fun aReleaseThatWentToAnotherWindowCostsNoPress() {
        Player().use { player ->
            player.after(15_100)
            player.key(Key.Enter, KeyEventType.KeyDown)
            player.state.forgetKey()
            player.key(Key.Enter, KeyEventType.KeyDown)
            player.key(Key.Enter, KeyEventType.KeyUp)
            assertEquals(1, player.pressed)
        }
    }

    @Test
    fun theVolumeKeysLeaveItAloneAndScrollingDoesNot() {
        Player().use { player ->
            player.after(10_000)
            for (key in listOf(Key.VolumeUp, Key.VolumeDown, Key.VolumeMute)) {
                player.key(key, KeyEventType.KeyDown)
                player.key(key, KeyEventType.KeyUp)
            }
            player.after(5_100)
            assertTrue(player.state.resting, "the wait went on")
            player.key(Key.VolumeUp, KeyEventType.KeyDown)
            player.key(Key.VolumeUp, KeyEventType.KeyUp)
            assertTrue(player.state.resting)

            player.scene.sendPointerEvent(PointerEventType.Scroll, Offset(600f, 200f), scrollDelta = Offset(0f, 1f))
            player.after(0)
            assertFalse(player.state.resting)
        }
    }

    @Test
    fun theSecondFingerOfTheWakingTouchPressesNothing() {
        Player().use { player ->
            player.after(15_100)
            player.fingers(PointerEventType.Press, true)
            player.fingers(PointerEventType.Press, true, true)
            player.fingers(PointerEventType.Release, false, true)
            assertTrue(player.state.blocksTouch, "one finger is still down")
            player.fingers(PointerEventType.Release, true)
            assertEquals(0, player.pressed)
        }
    }

    @Test
    fun whileItFadesItKeepsTheOldSong() {
        Player(motion = true).use { player ->
            player.after(15_100)
            repeat(30) { player.after(16) }
            val before = player.after(16)
            assertTrue(before.played() in 195..207, "half of a 402 wide line: ${before.played()}")

            player.song.value = "two"
            var after = player.after(0)
            // The fade starts a few frames after the song.
            repeat(5) { if (player.state.progress.value == 1f) after = player.after(0) }
            assertFalse(player.state.resting)
            assertTrue(player.state.progress.value in 0.5f..0.99f, "it is still fading: ${player.state.progress.value}")
            assertEquals(before.lines().first(), after.lines().first(), "the old title")
            assertEquals(before.played(), after.played(), "the old progress")
            repeat(30) { player.after(16) }
            assertFalse(player.state.onScreen)

            player.after(15_100)
            repeat(30) { player.after(16) }
            assertTrue(player.after(16).played() < 100, "the next rest is about the new song")
        }
    }

    @Test
    fun nothingOfItRunsUntilItComes() {
        Player().use { player ->
            player.after(14_900)
            assertFalse(player.state.onScreen)
            player.after(200)
            assertTrue(player.state.onScreen)
            player.finger(PointerEventType.Press)
            assertTrue(player.state.onScreen, "it still swallows the touch that sent it away")
            player.finger(PointerEventType.Release)
            assertFalse(player.state.onScreen)
        }
    }

    @Test
    fun anAccessibilityToolCanBringTheControlsBack() {
        Player().use { player ->
            assertTrue(player.wakeActions().isEmpty())
            player.after(15_100)
            val wake = player.wakeActions().single()
            wake.config[SemanticsActions.OnClick].action!!.invoke()
            player.after(0)
            assertFalse(player.state.resting)
            assertFalse(player.state.blocksTouch)
            assertTrue(player.wakeActions().isEmpty())
        }
    }

    @Test
    fun slatesPanelStandsAsDrawn() {
        val green = Color(0xFF00C853)
        val cover = ImageBitmap(8, 8).also { Canvas(it).drawRect(0f, 0f, 8f, 8f, Paint().apply { color = green }) }
        Player(look = slateResting(red), cover = cover).use { player ->
            val page = player.after(15_100)

            fun isCover(
                x: Int,
                y: Int,
            ) = page[x, y].let { it.green > 0.7f && it.red < 0.1f }
            val row = (0 until WIDTH).filter { isCover(it, HEIGHT / 2) }
            val column = (0 until HEIGHT).filter { isCover(200, it) }
            assertEquals(37.0, row.first().toDouble(), 1.0)
            assertEquals(345.0, row.size.toDouble(), 1.0)
            assertEquals(24.0, column.first().toDouble(), 1.0)
            assertEquals(345.0, column.size.toDouble(), 1.0)
        }
    }

    @Test
    fun theWholePosterDrifts() {
        fun lineAt(page: PixelMap): Pair<Int, Int> {
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH) if (page[x, y].let { it.red > 0.8f && it.green < 0.3f }) return x to y
            error("no line")
        }
        Player(look = slateResting(red)).use { player ->
            val (x, y) = lineAt(player.after(15_100))
            val (laterX, laterY) = lineAt(player.after(90_000))
            assertEquals(5.0, (laterX - x).toDouble(), 1.0, "after a minute and a half")
            assertEquals(3.3, (laterY - y).toDouble(), 1.0)
        }
    }

    @Test
    fun theTitleIsTheLargestThatFits() {
        val measurer = TextMeasurer(createFontFamilyResolver(), Density(1f), LayoutDirection.Ltr)

        // Mural's own font: the system's differs from one computer to the next.
        val geologica = FontFamily(Font("geologica-black", runBlocking { Res.readBytes("font/geologica_black.ttf") }, FontWeight.Black))

        fun style(size: Float) =
            TextStyle(
                fontFamily = geologica,
                fontSize = size.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.05).em,
                lineHeight = 0.96.em,
            )

        fun fits(
            title: String,
            size: Float,
        ): Boolean {
            val laid = measurer.measure(title, style(size), constraints = Constraints(maxWidth = 402))
            val wholeWords = (0 until laid.lineCount - 1).all { title[laid.getLineEnd(it) - 1] == ' ' }
            return laid.lineCount <= 2 && wholeWords && laid.size.width <= 402 && laid.size.height <= 200
        }
        for (title in listOf("Tide", "Harbour Lights Out", "The Long and Winding Story of a Lighthouse Keeper", "Unverwechselbarkeiten")) {
            val size = posterTitleSize(title, 66f, 402, 200f, measurer, ::style)
            assertTrue(size > TITLE_MIN, "$title is only $size")
            assertTrue(fits(title, size), "$title at $size")
            assertTrue(size == 66f || !fits(title, size + 1f), "$title could be larger than $size")
        }
        assertEquals(66f, posterTitleSize("Tide", 66f, 402, 200f, measurer, ::style))
    }

    @Test
    fun theWordsStayInTheWindow() {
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
