// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.shared.settings.HomeAPodcasts
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastPage
import com.metrolist.shared.ui.metroloop.home.a.HomeATopRowActions
import com.metrolist.shared.ui.metroloop.home.a.homeATopRow
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastActions
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotEquals

/** T140: Mural's Podcasts is composed once before its load starts, and the sign must still come. */
class PodcastFirstLoadSignTest {
    private var previousSettings: Settings? = null

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() {
        Settings.replaceSharedForTest(previousSettings)
    }

    @Test
    fun theSignComesWhenTheLoadStartsAfterTheFirstFrame() {
        val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        val owner =
            object : LifecycleOwner {
                override val lifecycle =
                    LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
            }
        var state by mutableStateOf(PodcastHomeState())
        val clock = StandardTestDispatcher()
        ImageComposeScene(393, 851, Density(1f), coroutineContext = clock) {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                MaterialTheme {
                    HomeAPodcastPage(
                        state,
                        look,
                        HomeBPodcastActions({}, {}, {}, {}, { null }),
                        HomeAPodcasts.SWITCH_AT_TOP,
                        homeATopRow(HomeSide.PODCASTS, HomeAPodcasts.SWITCH_AT_TOP, false),
                        HomeATopRowActions({}, {}, {}),
                        rememberScrollState(),
                        100.dp,
                        false,
                        {},
                    )
                }
            }
        }.use { scene ->
            var frame = 0L

            fun pixelAfter(ms: Long): Any {
                Snapshot.sendApplyNotifications()
                clock.scheduler.advanceTimeBy(ms)
                clock.scheduler.runCurrent()
                scene.render(++frame * 16_000_000L)
                clock.scheduler.runCurrent()
                // Well inside the lead shape, under the title.
                return scene
                    .render(++frame * 16_000_000L)
                    .toComposeImageBitmap()
                    .toPixelMap()[196, 420]
            }
            val idle = pixelAfter(0)
            state = PodcastHomeState(loading = true)
            pixelAfter(0)
            assertNotEquals(idle, pixelAfter(400))
        }
    }
}
