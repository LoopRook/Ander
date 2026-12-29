// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.page

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.shared.model.HistoryDateBucket
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.screens.HistoryPageScope
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** T160: the History page shows its shapes at once, and its songs fade in over them. */
class HistoryOpeningTest {
    private var previousSettings: Settings? = null

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() = Settings.replaceSharedForTest(previousSettings)

    private object StillPhone : MotionDurationScale {
        override val scaleFactor = 0f
    }

    private val today = HistoryDay("TODAY", HistoryDateBucket.TODAY, 4, "Ada", 0, 0L)
    private val songs = List(4) { HistoryEntryUi("$it", "s$it", "Song $it", "Ada", null, null, 0L, null) }

    private val empty = pageState(emptyList(), loading = false)
    private val waiting = pageState(null, loading = true)
    private val loaded = pageState(listOf(today), loading = false)

    private fun pageState(
        days: List<HistoryDay>?,
        loading: Boolean,
    ) = HistoryPageState(
        days = days,
        daySongs = if (days.isNullOrEmpty()) emptyMap() else mapOf("TODAY" to songs),
        sort = HistorySortMode.DATE_LISTENED,
        direction = SortDirection.DESCENDING,
        selectedIds = emptySet(),
        loading = loading,
        error = null,
        bottom = 100.dp,
        firstSongs = 4,
    )

    @Composable
    private fun Page(
        style: HomeStyle,
        state: HistoryPageState,
    ) {
        val owner =
            object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
            }
        CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            MaterialTheme {
                val kit = rememberPageKit(resolveHomeLook(HomeLookInput(style = style)))
                PageBackground(kit) {
                    HistoryPage(
                        kit,
                        state,
                        HistoryPageScope(emptyMap(), false, {}, { "now" }),
                        HistoryPageActions({}, {}, {}, {}, { _, _ -> }, {}, { _, _ -> }, {}, {}, null),
                        { "" },
                        {},
                    )
                }
            }
        }
    }

    /** The page's pixels [ms] after each other, starting with [first] and going on with [then] after the first picture. */
    private fun pictures(
        style: HomeStyle,
        first: HistoryPageState,
        then: HistoryPageState = first,
        motion: CoroutineContext = EmptyCoroutineContext,
        ms: List<Long>,
    ): List<List<Int>> {
        var state by mutableStateOf(first)
        val clock = StandardTestDispatcher()
        return ImageComposeScene(393, 851, Density(1f), coroutineContext = clock + motion) { Page(style, state) }.use { scene ->
            var now = 0L

            fun picture(after: Long): List<Int> {
                var image = scene.render(now * 1_000_000L)
                // Frame by frame, so an animation starts on the first and has moved by the last.
                repeat((after / 16).toInt() + 2) {
                    Snapshot.sendApplyNotifications()
                    clock.scheduler.advanceTimeBy(16)
                    clock.scheduler.runCurrent()
                    now += 16
                    image = scene.render(now * 1_000_000L)
                }
                val pixels = image.toComposeImageBitmap().toPixelMap()
                return PLACES.map { (x, y) -> pixels[x, y].hashCode() }
            }
            ms.mapIndexed { index, after ->
                picture(after).also { if (index == 0) state = then }
            }
        }
    }

    @Test
    fun theShapesStandThereFromTheStart() {
        for (style in STYLES) {
            val (shapes) = pictures(style, waiting, ms = listOf(0))
            val (nothing) = pictures(style, empty, ms = listOf(0))
            val covered = shapes.zip(nothing).count { (a, b) -> a != b }
            assertTrue(covered > PLACES.size / 3, "$style: only $covered of ${PLACES.size} places are covered")
        }
    }

    @Test
    fun theSongsFadeInOverTheShapes() {
        for (style in STYLES) {
            val (opened) = pictures(style, loaded, ms = listOf(600))
            val (shapes, between, arrived) = pictures(style, waiting, loaded, ms = listOf(0, 100, 600))
            assertNotEquals(shapes, between, "$style has not begun")
            assertNotEquals(opened, between, "$style popped in")
            assertEquals(opened, arrived, "$style does not end as the page itself")
        }
    }

    @Test
    fun withAnimationsOffTheSongsAreSimplyThere() {
        for (style in STYLES) {
            val (opened) = pictures(style, loaded, motion = StillPhone, ms = listOf(600))
            val (_, next) = pictures(style, waiting, loaded, StillPhone, listOf(0, 32))
            assertEquals(opened, next, "$style still moves")
        }
    }

    private companion object {
        val STYLES = listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)

        /** A grid over everything below the title. */
        val PLACES = (180..740 step 8).flatMap { y -> (4..388 step 16).map { x -> x to y } }
    }
}
