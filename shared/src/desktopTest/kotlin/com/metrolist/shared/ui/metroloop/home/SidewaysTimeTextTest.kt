/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T146: Slate's "How long have you got?" on a phone held sideways: no panel covers the heading, and "minutes" is whole on every
 * panel, on a small phone and with large text.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastActions
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastPage
import com.metrolist.shared.ui.metroloop.home.b.LocalHomeBAnimations
import com.metrolist.shared.ui.metroloop.home.b.PODCAST_TIME_HEADING_TOP
import com.metrolist.shared.ui.metroloop.home.b.PODCAST_TIME_SCENE_TOP
import com.metrolist.shared.ui.metroloop.home.b.PodcastTimeMemory
import com.metrolist.shared.ui.metroloop.home.b.ProjectedBox
import com.metrolist.shared.ui.metroloop.home.b.TIME_ORIGIN_Y
import com.metrolist.shared.ui.metroloop.home.b.depthScale
import com.metrolist.shared.ui.metroloop.home.b.projectPlace
import com.metrolist.shared.ui.metroloop.home.b.timePanelPlace
import com.metrolist.shared.ui.metroloop.home.b.timePanelZ
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.NavigationState
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val DENSITY = 4f
private const val INSET = 95.3f

/** The free space inside a time panel's edges, in design units. */
private const val PAD_X = 16f
private const val PAD_Y = 15f

class SidewaysTimeTextTest {
    private var previousSettings: Settings? = null
    private val previousChoice = PodcastTimeMemory.last

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() {
        Settings.replaceSharedForTest(previousSettings)
        PodcastTimeMemory.last = previousChoice
    }

    private val choice = HomeThemeChoice.FROM_COVER
    private val look =
        assertNotNull(
            resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_B, themeA = choice, themeB = choice, cover = Color(0xFFB05060))),
        )
    private val episode =
        Episode(SongItem(id = "e", title = "Toast", thumbnail = null, artists = emptyList(), album = null), "show", 3_600_000, 1_800_000, 1)

    /** A phone's page beside the rail, in dp, with its text size. */
    private data class Phone(
        val width: Float,
        val height: Float,
        val font: Float,
    ) {
        val columns = sidewaysColumns(width, height, statusBarDp = 0f, bottomDp = INSET)
    }

    private val phones =
        listOf(
            Phone(718f, 392.7f, 1f),
            Phone(718f, 392.7f, 1.5f),
            Phone(544f, 360f, 1f),
            Phone(544f, 360f, 1.5f),
            Phone(544f, 360f, 2f),
        )

    private fun page(
        phone: Phone,
        chosen: TimeChoice,
    ): Bitmap {
        PodcastTimeMemory.last = chosen
        val state = PodcastHomeState(carryOn = listOf(episode), loaded = true)
        val actions = HomeBPodcastActions({}, {}, {}, {}, { episode })
        val scene =
            ImageComposeScene((phone.width * DENSITY).toInt(), (phone.height * DENSITY).toInt(), Density(DENSITY, phone.font)) {
                val navigator =
                    remember {
                        val home: Screen = Screen.Home
                        Navigator(NavigationState(home, mutableStateOf(home), mapOf(home to NavBackStack(home))))
                    }
                val scroll = remember { ScrollState(0) }
                CompositionLocalProvider(
                    LocalNavigator provides navigator,
                    LocalAnderHomeSideways provides true,
                    LocalHomeBAnimations provides false,
                ) {
                    MaterialTheme {
                        HomeBPodcastPage(state, look, actions, HomeTopButtons.WITH_NAMES, HomeCubeSides.ACRYLIC, scroll, INSET.dp, {})
                    }
                }
            }
        try {
            repeat(4) { scene.render(it * 16_000_000L) }
            return Bitmap.makeFromImage(scene.render(100_000_000L))
        } finally {
            scene.close()
        }
    }

    private fun box(
        panel: TimeChoice,
        chosen: TimeChoice,
    ): ProjectedBox = projectPlace(timePanelPlace(panel, timePanelZ(chosen, panel)), TIME_ORIGIN_Y)

    private fun Phone.x(units: Float): Int = (units * columns.listScale * DENSITY).roundToInt()

    /** The page's row for [units] under the scene's top: the heading stands on the buttons' line and the scene keeps its place under it. */
    private fun Phone.y(units: Float): Int {
        val scene = SIDEWAYS_HEADING_TOP - PODCAST_TIME_HEADING_TOP + PODCAST_TIME_SCENE_TOP
        return ((columns.top + (scene + units) * columns.listScale) * DENSITY).roundToInt()
    }

    private fun far(
        a: Int,
        b: Int,
    ): Int = listOf(0, 8, 16).maxOf { abs((a shr it and 0xFF) - (b shr it and 0xFF)) }

    private fun everyPanel(check: (Phone, Bitmap, TimeChoice, TimeChoice, String) -> Unit) {
        for (phone in phones) {
            for (chosen in TimeChoice.entries) {
                val page = page(phone, chosen)
                for (panel in TimeChoice.entries) check(phone, page, panel, chosen, "$panel with $chosen chosen, $phone")
            }
        }
    }

    @Test
    fun noPanelCoversTheHeading() =
        everyPanel { phone, page, panel, chosen, where ->
            val box = box(panel, chosen)
            val top = phone.y(box.top)
            // Letters that go on under the panel are still there right above it.
            for (y in top - 3..top - 2) {
                for (x in phone.x(box.left)..phone.x(box.left + box.width)) {
                    assertTrue(far(page.getColor(x, y), look.ink.toArgb()) > 60, "the heading reaches $where")
                }
            }
        }

    @Test
    fun theNumberAndMinutesAreWholeOnEveryPanel() =
        everyPanel { phone, page, panel, chosen, where ->
            val box = box(panel, chosen)
            val scale = depthScale(timePanelZ(chosen, panel))
            val left = phone.x(box.left + PAD_X * scale)
            val right = phone.x(box.left + box.width - PAD_X * scale)
            val top = phone.y(box.top + PAD_Y * scale)
            val bottom = phone.y(box.top + box.height - PAD_Y * scale)
            val paper = page.getColor(left - 8, bottom)

            fun ink(
                x: Int,
                y: Int,
            ) = far(page.getColor(x, y), paper) > 60

            fun inkRow(y: Int) = (left..right).any { ink(it, y) }

            // Cut words go right up to the edge of their room.
            assertTrue((bottom - 2..bottom + 2).none { inkRow(it) }, "minutes is cut off below: $where")
            assertTrue((right - 1..right + 2).none { x -> (top..bottom).any { ink(x, it) } }, "cut off at the side: $where")
            val end = assertNotNull((bottom downTo top).firstOrNull { inkRow(it) }, "no words: $where")
            val start = (end downTo top).first { !inkRow(it) } + 1
            val columns = (left - 4..right).map { x -> (start..end).any { ink(x, it) } }
            assertEquals("minutes".length, columns.zipWithNext().count { (a, b) -> !a && b }, "the letters of minutes: $where")
        }
}
