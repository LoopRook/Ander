// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.ui.metroloop.layout.MetroLoopActionPlan
import com.metrolist.shared.ui.metroloop.layout.MetroLoopActionRow
import com.metrolist.shared.ui.metroloop.layout.MetroLoopPlayerControls
import com.metrolist.shared.ui.metroloop.layout.planSidewaysRow
import com.metrolist.shared.ui.metroloop.layout.sidewaysFullDeckSizes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T147: the real pieces of the sideways deck against the sizes the plan counts with, and the touch room of the Next line. */
class SidewaysDeckPiecesTest {
    private val density = Density(1f)
    private val sizes = sidewaysFullDeckSizes(351.dp, 368.7.dp, 5, density, showsNext = true)

    @Test
    fun noPieceIsTallerThanThePlanCounts() {
        val heights = mutableMapOf<String, Int>()

        @Composable
        fun Piece(
            name: String,
            content: @Composable () -> Unit,
        ) = Box(Modifier.width(351.dp).onSizeChanged { heights[name] = it.height }) { content() }
        ImageComposeScene(400, 600, density) {
            MaterialTheme {
                Column {
                    Piece("title") { Text("Harbour Lights Out", style = sizes.titleStyle()!!, maxLines = 1) }
                    Piece("artist") { Text("Night Ferry", style = sizes.artistStyle()!!, maxLines = 1) }
                    Piece("time") { Text("2:54", style = sizes.timeStyle()!!, maxLines = 1) }
                    Piece("controls") {
                        MetroLoopPlayerControls(
                            isPlaying = true,
                            isLoading = false,
                            showLoadingIndicator = false,
                            onSkipPrevious = {},
                            onTogglePlay = {},
                            onSkipNext = {},
                            isShuffleOn = false,
                            onToggleShuffle = {},
                            repeatMode = 0,
                            onToggleRepeat = {},
                            contentColor = Color.White,
                            squish = false,
                            playButtonSize = sizes.play,
                            skipButtonSize = sizes.skip,
                            modeButtonSize = sizes.mode,
                        )
                    }
                    Piece("actions") {
                        MetroLoopActionRow(
                            plan = MetroLoopActionPlan(planSidewaysRow(isListenTogetherGuest = false, castAvailable = true), emptyList()),
                            isLyricsVisible = false,
                            onLyricsClick = {},
                            sleepTimerState = SleepTimerState(),
                            onSleepTimerClick = {},
                            onQueueClick = {},
                            isCasting = false,
                            onCastClick = {},
                            onMenuClick = {},
                            squish = false,
                            buttonSize = sizes.action,
                            gap = sizes.actionGap,
                        )
                    }
                }
            }
        }.use { it.render(0) }
        val text = sizes.text
        val counted =
            mapOf(
                "title" to text.titleLine.value,
                "artist" to text.artistLine.value,
                "time" to text.timeLine.value,
                "controls" to sizes.play.value,
                "actions" to sizes.action.value,
            )
        assertEquals(counted.keys, heights.keys)
        for ((name, height) in heights) assertTrue(height <= counted.getValue(name) + 1f, "$name is $height, counted ${counted[name]}")
    }

    @Test
    fun theNextLineAnswersTo48DpAndTakesNothingFromTheButtons() {
        var next = 0
        var button = 0
        ImageComposeScene(400, 200, density) {
            MaterialTheme {
                // As in the deck: the action row with its 4 dp, then the line's 40 dp.
                Column(Modifier.width(351.dp).padding(top = 20.dp)) {
                    Box(
                        Modifier
                            .padding(vertical = 4.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable { button++ },
                    )
                    SidewaysNextLine("Tide", "Night Ferry", Color.White, { next++ }, Modifier.fillMaxWidth().height(40.dp))
                }
            }
        }.use { scene ->
            var frame = 0L
            scene.render(frame)

            fun tap(y: Float) {
                for (type in listOf(PointerEventType.Press, PointerEventType.Release)) {
                    scene.sendPointerEvent(type, Offset(100f, y), type = PointerType.Touch)
                    frame += 16_000_000L
                    scene.render(frame)
                }
            }
            val top = 78f
            tap(top + 20f)
            assertEquals(1, next)
            tap(top - 3f)
            assertEquals(2, next, "above the line")
            tap(top + 43f)
            assertEquals(3, next, "below the line")
            tap(top - 6f)
            assertEquals(3, next)
            assertEquals(1, button, "the button above keeps all of itself")
        }
    }
}
