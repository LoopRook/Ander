/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T146: on a small phone held sideways a finger 23.5 dp from the middle of a play button or a small cover still hits it, and where
 * the language is written right to left Slate's and Mural's covers are drawn and touched on the mirrored side.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeAPodcasts
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.a.HomeAPage
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastPage
import com.metrolist.shared.ui.metroloop.home.a.HomeATopRowActions
import com.metrolist.shared.ui.metroloop.home.a.MixASidewaysPose
import com.metrolist.shared.ui.metroloop.home.a.homeATopRow
import com.metrolist.shared.ui.metroloop.home.b.HomeBActions
import com.metrolist.shared.ui.metroloop.home.b.HomeBPage
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastActions
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastPage
import com.metrolist.shared.ui.metroloop.home.b.LocalHomeBAnimations
import com.metrolist.shared.ui.metroloop.home.b.MixBSidewaysFronts
import com.metrolist.shared.ui.metroloop.home.b.carryPlayBox
import com.metrolist.shared.ui.metroloop.home.b.mixSidewaysSlots
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist
import com.metrolist.shared.ui.metroloop.home.picks.YourMix
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.NavigationState
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/** The page beside the rail of a 640 x 360 dp phone. */
private const val WIDTH = 544f
private const val HEIGHT = 360f
private const val DENSITY = 2f
private const val INSET = 95.3f

/** Inside a 48 dp square around the middle, outside most of what is drawn here. */
private const val FINGER = 23.5f

class SidewaysTouchTest {
    private var previousSettings: Settings? = null
    private val hits = mutableListOf<String>()
    private val columns = sidewaysColumns(WIDTH, HEIGHT, statusBarDp = 0f, bottomDp = INSET)

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() {
        Settings.replaceSharedForTest(previousSettings)
    }

    private fun song(id: String) = SongItem(id = id, title = id, thumbnail = null, artists = emptyList(), album = null)

    private val picks =
        HomePicksState(
            leaders = List(5) { KnownArtist("artist$it", "Name $it", null, 9, 9, 9) },
            mix = YourMix("artist0", List(30) { song("m$it") }, emptySet()),
            mixSettled = true,
        )
    private val shows = PodcastHomeState(carryOn = listOf(Episode(song("episode"), "show", 3_600_000, 600_000, 1)), loaded = true)
    private val music =
        HomeBActions({ _, _ -> hits += "play" }, {}, {}, {}, {}, {}, {}, { hits += it }, { _, _ -> }, {})
    private val podcasts = HomeBPodcastActions({ hits += it.id }, {}, {}, {}, { null })

    private enum class Page { MURAL, MURAL_PODCASTS, SLATE_FLOATING, SLATE_CUBES, SLATE_PODCASTS }

    private fun <T> onPage(
        page: Page,
        rtl: Boolean,
        test: ImageComposeScene.() -> T,
    ): T {
        val style = if (page == Page.MURAL || page == Page.MURAL_PODCASTS) HomeStyle.HOME_A else HomeStyle.HOME_B
        val choice = HomeThemeChoice.FROM_COVER
        val look = assertNotNull(resolveHomeLook(HomeLookInput(style = style, themeA = choice, themeB = choice, cover = Color(0xFF9FA8B8))))
        val rowActions = HomeATopRowActions({}, {}, {})
        val sits = HomeAPodcasts.SWITCH_AT_TOP
        val names = HomeTopButtons.WITH_NAMES
        val sides = HomeCubeSides.ACRYLIC
        val scene =
            ImageComposeScene((WIDTH * DENSITY).toInt(), (HEIGHT * DENSITY).toInt(), Density(DENSITY)) {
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
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    MaterialTheme {
                        when (page) {
                            Page.MURAL -> {
                                val row = homeATopRow(HomeSide.MUSIC, sits, false)
                                HomeAPage(picks, look, music, row, rowActions, scroll, INSET.dp, false, {}, settled = true)
                            }

                            Page.MURAL_PODCASTS -> {
                                val row = homeATopRow(HomeSide.PODCASTS, sits, false)
                                HomeAPodcastPage(shows, look, podcasts, sits, row, rowActions, scroll, INSET.dp, false, {})
                            }

                            Page.SLATE_FLOATING, Page.SLATE_CUBES -> {
                                val mix = if (page == Page.SLATE_CUBES) HomeMixLook.CUBES else HomeMixLook.FLOATING
                                HomeBPage(picks, look, music, names, mix, sides, scroll, INSET.dp, {}, settled = true)
                            }

                            Page.SLATE_PODCASTS -> {
                                HomeBPodcastPage(shows, look, podcasts, names, sides, scroll, INSET.dp, {})
                            }
                        }
                    }
                }
            }
        try {
            repeat(4) { scene.render(it * 16_000_000L) }
            return scene.test()
        } finally {
            scene.close()
        }
    }

    /** Where ([x], [y]) of the fixed column's box is on the page, in dp. */
    private fun at(
        x: Float,
        y: Float,
        rtl: Boolean,
    ): Offset {
        val left = columns.list + columns.fixedLeft + x * columns.fixedScale
        return Offset(if (rtl) WIDTH - left else left, columns.top + columns.fixedTop + y * columns.fixedScale)
    }

    private fun ImageComposeScene.tap(place: Offset) {
        sendPointerEvent(PointerEventType.Press, place * DENSITY, timeMillis = 100, type = PointerType.Touch)
        render(100_000_000L)
        sendPointerEvent(PointerEventType.Release, place * DENSITY, timeMillis = 150, type = PointerType.Touch)
        render(150_000_000L)
    }

    private fun hitsAround(
        page: Page,
        x: Float,
        y: Float,
        expected: String,
    ) {
        for (rtl in listOf(false, true)) {
            for ((dx, dy) in listOf(-FINGER to 0f, FINGER to 0f, 0f to -FINGER, 0f to FINGER)) {
                hits.clear()
                onPage(page, rtl) { tap(at(x, y, rtl) + Offset(dx, dy)) }
                assertEquals(listOf(expected), hits, "$page, right to left $rtl, finger at $dx, $dy")
            }
        }
    }

    @Test
    fun slatesPlayButtonsAreHitBesideThem() {
        val pose = MixBSidewaysFronts
        hitsAround(Page.SLATE_CUBES, pose.playLeft + pose.playSize / 2f, pose.playTop + pose.playSize / 2f, "play")
        val carry = carryPlayBox(columns.fixedScale).center
        hitsAround(Page.SLATE_PODCASTS, carry.x, carry.y, "episode")
    }

    @Test
    fun slatesFrontCoversAreHitBesideThem() {
        for ((page, look) in listOf(Page.SLATE_FLOATING to HomeMixLook.FLOATING, Page.SLATE_CUBES to HomeMixLook.CUBES)) {
            val slots = mixSidewaysSlots(look, 5, leader = 0, order = List(5) { it })
            for (index in 1..3) hitsAround(page, slots[index].x, slots[index].y, "artist$index")
        }
    }

    @Test
    fun muralsPlayButtonsAndCoversAreHitBesideThem() {
        val pose = MixASidewaysPose
        hitsAround(Page.MURAL, pose.playLeft + pose.playSize / 2f, pose.playTop + pose.playSize / 2f, "play")
        for (index in 1 until pose.covers) {
            val slot = pose.slot(0f, index)
            hitsAround(Page.MURAL, slot.x + slot.size / 2f, slot.y + slot.size / 2f, "artist$index")
        }
        // The card is 364 wide from 12 and ends at 325; the button is 64 big and stands 18 from its corner.
        hitsAround(Page.MURAL_PODCASTS, 12f + 364f - 18f - 32f, 325f - 18f - 32f, "episode")
    }

    /** The color [place] dp has on the page. */
    private fun ImageComposeScene.color(place: Offset): Int =
        Bitmap.makeFromImage(render(200_000_000L)).getColor((place.x * DENSITY).roundToInt(), (place.y * DENSITY).roundToInt())

    @Test
    fun rightToLeftTheCoversAreDrawnOnTheMirroredSide() {
        val slate = mixSidewaysSlots(HomeMixLook.FLOATING, 5, leader = 0, order = List(5) { it })
        // A point near each cover's middle, off its letter, and one beside every cover.
        val points =
            mapOf(
                Page.SLATE_FLOATING to slate.take(4).map { it.x - it.size * 0.4f to it.y - it.size * 0.4f },
                Page.MURAL to List(4) { MixASidewaysPose.slot(0f, it) }.map { it.x + it.size * 0.2f to it.y + it.size / 2f },
            )
        for ((page, places) in points) {
            val drawn = onPage(page, rtl = false) { places.map { (x, y) -> color(at(x, y, false)) } }
            val mirrored = onPage(page, rtl = true) { places.map { (x, y) -> color(at(x, y, true)) } }
            assertEquals(drawn, mirrored, "$page")
            drawn.forEach { assertNotEquals(0, it, "$page: a cover is there") }
        }
    }
}
