// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import com.metrolist.shared.ui.metroloop.layout.miniPlayerPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T134: the player sheet is as wide as the window, but only the docked card may take touches. The page beside it keeps its own. */
class MiniPlayerTouchTest {
    private class Got(
        val pageTaps: Int,
        val cardTaps: Int,
        val pageScroll: Float,
        val sheetMoved: Boolean,
    )

    /** One finger down at [from] and up at [to], in an 891 x 411 window with the card in its bottom right 401 x 64. */
    private fun touch(
        from: Offset,
        to: Offset = from,
    ): Got {
        var pageTaps = 0
        var cardTaps = 0
        var pageScroll = 0f
        var sheet: BottomSheetState? = null
        var sheetMoved = false
        ImageComposeScene(891, 411, Density(1f)) {
            val state =
                rememberBottomSheetState(
                    dismissedBound = 0.dp,
                    collapsedBound = 64.dp,
                    expandedBound = 411.dp,
                    initialAnchor = COLLAPSED_ANCHOR,
                ).also { sheet = it }
            val pageState =
                rememberScrollableState {
                    pageScroll += it
                    it
                }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().scrollable(pageState, Orientation.Vertical).clickable { pageTaps++ })
                BottomSheet(
                    state = state,
                    isCollapsedContentClickable = false,
                    morphCollapsedContainer = true,
                    collapsedContent = {
                        PlayerSheetSurface(
                            modifier =
                                Modifier
                                    .miniPlayerPlace(docked = true, windowWidth = 891.dp, cardPadding = 0.dp, start = { 0.dp })
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                            color = Color.Gray,
                            cornerRadius = 32.dp,
                            elevation = 0.dp,
                            onClick = { cardTaps++ },
                        ) { Box(Modifier.fillMaxSize()) }
                    },
                ) {}
            }
        }.use { scene ->
            var frame = 0L

            fun frames() =
                repeat(5) {
                    scene.render(frame * 16_000_000L)
                    frame++
                    if (sheet?.isCollapsed != true) sheetMoved = true
                }

            fun send(
                type: PointerEventType,
                at: Offset,
            ) {
                scene.sendPointerEvent(type, at, timeMillis = frame * 16, type = PointerType.Touch)
                frames()
            }
            frames()
            send(PointerEventType.Press, from)
            if (to != from) (1..8).forEach { send(PointerEventType.Move, from + (to - from) * (it / 8f)) }
            send(PointerEventType.Release, to)
        }
        return Got(pageTaps, cardTaps, pageScroll, sheetMoved)
    }

    @Test
    fun aTapBesideTheDockedCardGoesToThePage() {
        // The second one is 20 dp before the card.
        for (x in listOf(100f, 470f)) {
            val got = touch(Offset(x, 380f))
            assertEquals(1, got.pageTaps, "at $x")
            assertEquals(0, got.cardTaps, "at $x")
        }
    }

    @Test
    fun aDragBesideTheDockedCardScrollsThePageAndLeavesThePlayerShut() {
        val got = touch(Offset(300f, 380f), Offset(300f, 120f))
        assertTrue(got.pageScroll < -100f, "${got.pageScroll}")
        assertEquals(false, got.sheetMoved)
    }

    @Test
    fun theDockedCardTakesItsOwnTapsAndDrags() {
        val tap = touch(Offset(700f, 380f))
        assertEquals(0, tap.pageTaps)
        assertEquals(1, tap.cardTaps)
        val drag = touch(Offset(700f, 380f), Offset(700f, 120f))
        assertEquals(0f, drag.pageScroll)
        assertTrue(drag.sheetMoved)
    }
}
