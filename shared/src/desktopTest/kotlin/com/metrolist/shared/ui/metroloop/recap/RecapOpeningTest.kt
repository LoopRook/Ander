// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** The story starts at its first page each time it is opened, and stays where it is while it is open. */
@OptIn(ExperimentalComposeUiApi::class)
class RecapOpeningTest {
    private lateinit var pager: PagerState
    private var open by mutableStateOf(true)

    @Composable
    private fun Story() {
        pager = rememberPagerState { 5 }
        HorizontalPager(pager, Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize()) }
    }

    /** The app as the navigator shows it: a page that was closed keeps its saved state. */
    private suspend fun app(
        registry: SaveableStateRegistry,
        fresh: Boolean = true,
        test: suspend (frame: suspend () -> Unit) -> Unit,
    ) {
        val scene =
            ImageComposeScene(400, 800) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    val pages = rememberSaveableStateHolder()
                    if (open) pages.SaveableStateProvider("recap") { if (fresh) FreshEachOpening { Story() } else Story() }
                }
            }
        var now = 0L
        try {
            val frame: suspend () -> Unit = {
                repeat(5) {
                    now += 20_000_000L
                    scene.render(now)
                    delay(1)
                }
            }
            frame()
            test(frame)
        } finally {
            scene.close()
        }
    }

    private fun registry(saved: Map<String, List<Any?>>? = null) = SaveableStateRegistry(saved) { true }

    private suspend fun leaveOnPageFourAndOpenAgain(frame: suspend () -> Unit) {
        pager.requestScrollToPage(3)
        frame()
        assertEquals(3, pager.currentPage)
        open = false
        frame()
        open = true
        frame()
    }

    @Test
    fun aStoryThatIsOpenedAgainStartsAtTheFirstPage() =
        runBlocking {
            app(registry()) { frame ->
                repeat(3) {
                    leaveOnPageFourAndOpenAgain(frame)
                    assertEquals(0, pager.currentPage)
                }
            }
        }

    /** Proves that the test sees what the owner saw: without the fix the page comes back. */
    @Test
    fun withoutItTheClosedPageWouldComeBack() =
        runBlocking {
            app(registry(), fresh = false) { frame ->
                leaveOnPageFourAndOpenAgain(frame)
                assertEquals(3, pager.currentPage)
            }
        }

    @Test
    fun anOpenStoryKeepsItsPageWhenAndroidBuildsTheScreenAgain() =
        runBlocking {
            val before = registry()
            var saved = emptyMap<String, List<Any?>>()
            app(before) { frame ->
                pager.requestScrollToPage(3)
                frame()
                saved = before.performSave()
            }
            app(registry(saved)) { assertEquals(3, pager.currentPage) }
        }
}
