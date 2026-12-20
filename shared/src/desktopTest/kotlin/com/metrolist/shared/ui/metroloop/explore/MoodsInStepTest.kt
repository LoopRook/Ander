// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val FRAME_MS = 10L

/** The moods' names (above, 100 wide each) and cards (below, a page wide) stay on one mood, whichever of the two is moved. */
@OptIn(ExperimentalComposeUiApi::class)
class MoodsInStepTest {
    private lateinit var names: LazyListState
    private lateinit var cards: PagerState
    private lateinit var scope: CoroutineScope

    private inner class Page(
        private val scene: ImageComposeScene,
    ) {
        private val start = System.nanoTime()

        suspend fun run(millis: Long) =
            repeat((millis / FRAME_MS).toInt()) {
                scene.render(System.nanoTime() - start)
                delay(FRAME_MS)
            }

        /** A finger moving [by] sideways over the cards. */
        suspend fun swipeCards(by: Float) {
            val from = Offset(150f + -by / 2, 200f)
            send(PointerEventType.Press, from)
            for (step in 1..6) {
                run(FRAME_MS)
                send(PointerEventType.Move, from + Offset(by * step / 6, 0f))
            }
            send(PointerEventType.Release, from + Offset(by, 0f))
        }

        private fun send(
            type: PointerEventType,
            at: Offset,
        ) = scene.sendPointerEvent(type, at, timeMillis = (System.nanoTime() - start) / 1_000_000, type = PointerType.Touch)

        suspend fun bothOn(index: Int) {
            run(1500)
            assertEquals(index, names.firstVisibleItemIndex)
            assertEquals(0, names.firstVisibleItemScrollOffset)
            assertEquals(index, cards.currentPage)
            assertEquals(0f, cards.currentPageOffsetFraction)
        }
    }

    private fun onPage(
        animationsOn: Boolean,
        test: suspend Page.() -> Unit,
    ) = runBlocking {
        val scene =
            ImageComposeScene(300, 300, coroutineContext = coroutineContext) {
                names = rememberLazyListState(2)
                cards = rememberPagerState(2) { 8 }
                scope = rememberCoroutineScope()
                KeepMoodsInStep(names, cards, { names.firstVisibleItemIndex }, animationsOn)
                Column(Modifier.size(300.dp)) {
                    LazyRow(Modifier.fillMaxWidth(), names, PaddingValues(end = 200.dp)) {
                        items(8) { Box(Modifier.size(100.dp)) }
                    }
                    HorizontalPager(cards, Modifier.fillMaxWidth().height(200.dp)) { Box(Modifier.size(300.dp, 200.dp)) }
                }
            }
        try {
            Page(scene).test()
        } finally {
            scene.close()
        }
    }

    @Test
    fun aSwipedCardTakesTheNamesAlong() =
        onPage(animationsOn = true) {
            bothOn(2)
            swipeCards(-200f)
            bothOn(3)
            swipeCards(-200f)
            bothOn(4)
            swipeCards(200f)
            bothOn(3)
        }

    @Test
    fun aChosenNameTakesTheCardAlongHoweverFar() =
        onPage(animationsOn = true) {
            run(100)
            for (far in listOf(7, 0, 5)) {
                scope.launch { names.animateScrollToItem(far) }
                bothOn(far)
            }
        }

    @Test
    fun withoutAnimationsTheyStillAgree() =
        onPage(animationsOn = false) {
            run(100)
            swipeCards(-200f)
            bothOn(3)
            scope.launch { names.scrollToItem(6) }
            bothOn(6)
        }

    @Test
    fun aCardCaughtOnItsWayEndsOnTheNamesMood() =
        onPage(animationsOn = true) {
            run(100)
            scope.launch { names.animateScrollToItem(6) }
            run(120)
            swipeCards(-60f)
            run(2000)
            assertEquals(names.firstVisibleItemIndex, cards.currentPage)
            assertEquals(0f, cards.currentPageOffsetFraction)
            assertNotEquals(2, cards.currentPage)
        }
}
