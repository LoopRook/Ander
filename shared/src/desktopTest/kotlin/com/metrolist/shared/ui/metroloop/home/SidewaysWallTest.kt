/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: the app draws one wall behind the rail and the page, so the sideways pages draw none, and with animations off the wall
 * takes a new color at once.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import com.metrolist.shared.settings.HomeAPodcasts
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.explore.ExploreActions
import com.metrolist.shared.ui.metroloop.explore.ExplorePage
import com.metrolist.shared.ui.metroloop.explore.ExploreState
import com.metrolist.shared.ui.metroloop.explore.ExploreStatus
import com.metrolist.shared.ui.metroloop.home.a.HomeAPage
import com.metrolist.shared.ui.metroloop.home.a.HomeAPodcastPage
import com.metrolist.shared.ui.metroloop.home.a.HomeATopRowActions
import com.metrolist.shared.ui.metroloop.home.a.homeATopRow
import com.metrolist.shared.ui.metroloop.home.b.HomeBActions
import com.metrolist.shared.ui.metroloop.home.b.HomeBPage
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastActions
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastPage
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import com.metrolist.shared.ui.metroloop.library.libraryBackground
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.NavigationState
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

private const val WIDTH = 795
private const val HEIGHT = 411

class SidewaysWallTest {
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

    private fun look(
        style: HomeStyle,
        cover: Color = Color(0xFF9FA8B8),
    ) = assertNotNull(
        resolveHomeLook(
            HomeLookInput(style = style, themeA = HomeThemeChoice.FROM_COVER, themeB = HomeThemeChoice.FROM_COVER, cover = cover),
        ),
    )

    private fun scene(content: @Composable () -> Unit) =
        ImageComposeScene(WIDTH, HEIGHT, Density(1f)) {
            val navigator =
                remember {
                    val home: Screen = Screen.Home
                    Navigator(NavigationState(home, mutableStateOf(home), mapOf(home to NavBackStack(home))))
                }
            CompositionLocalProvider(LocalNavigator provides navigator, LocalAnderHomeSideways provides true) {
                MaterialTheme { content() }
            }
        }

    /**
     * The colors down the page's left and right edges, where only a wall can be. T146: the left middle one is taken below the
     * first card, as the empty Slate podcast page's card stands at the left now and its soft shadow reaches the edge.
     */
    private fun ImageComposeScene.edges(frame: Long): List<Int> {
        val bitmap = Bitmap.makeFromImage(render(frame * 16_000_000L))
        return listOf(1 to HEIGHT * 3 / 4, WIDTH - 2 to HEIGHT / 2).flatMap { (x, middle) ->
            listOf(1, middle, HEIGHT - 2).map { y -> bitmap.getColor(x, y) }
        }
    }

    private fun ImageComposeScene.settledEdges(): List<Int> = (0L..5L).map { edges(it) }.last()

    private fun edgesOf(content: @Composable () -> Unit): List<Int> {
        val scene = scene(content)
        try {
            return scene.settledEdges()
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun Page(
        name: String,
        look: HomeLook,
    ) {
        val scroll = remember { ScrollState(0) }
        val picks = HomePicksState()
        val shows = PodcastHomeState(loaded = true)
        val homeActions = HomeBActions({ _, _ -> }, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, {})
        val podcastActions = HomeBPodcastActions({}, {}, {}, {}, { null })
        val rowActions = HomeATopRowActions({}, {}, {})
        val sits = HomeAPodcasts.SWITCH_AT_TOP
        val names = HomeTopButtons.WITH_NAMES
        val sides = HomeCubeSides.ACRYLIC
        when (name) {
            "Mural" -> {
                val row = homeATopRow(HomeSide.MUSIC, sits, false)
                HomeAPage(picks, look, homeActions, row, rowActions, scroll, 76.dp, false, {}, settled = true, onExplore = {})
            }

            "Mural podcasts" -> {
                val row = homeATopRow(HomeSide.PODCASTS, sits, false)
                HomeAPodcastPage(shows, look, podcastActions, sits, row, rowActions, scroll, 76.dp, false, {})
            }

            "Slate" -> {
                HomeBPage(picks, look, homeActions, names, HomeMixLook.NAMES, sides, scroll, 76.dp, {}, settled = true, onExplore = {})
            }

            "Slate podcasts" -> {
                HomeBPodcastPage(shows, look, podcastActions, names, sides, scroll, 76.dp, {})
            }

            "Mural library", "Slate library" -> {
                Box(Modifier.fillMaxSize().libraryBackground(look))
            }

            else -> {
                val status = ExploreStatus(online = true, animationsOn = false, bottomInset = 76.dp, searchRoom = 0.dp)
                ExplorePage(ExploreState(), emptyMap(), look, status, ExploreActions({}, {}, {}, {}, {}))
            }
        }
    }

    @Test
    fun thePagesDrawNoWallOfTheirOwn() {
        val pages =
            listOf(
                "Mural" to HomeStyle.HOME_A,
                "Mural podcasts" to HomeStyle.HOME_A,
                "Mural search" to HomeStyle.HOME_A,
                "Mural library" to HomeStyle.HOME_A,
                "Slate" to HomeStyle.HOME_B,
                "Slate podcasts" to HomeStyle.HOME_B,
                "Slate search" to HomeStyle.HOME_B,
                "Slate library" to HomeStyle.HOME_B,
            )
        for ((name, style) in pages) {
            assertEquals(List(6) { 0 }, edgesOf { Page(name, look(style)) }, name)
        }
    }

    @Test
    fun withAnimationsOffTheWallTakesANewColorAtOnce() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            val before = look(style, Color(0xFF2255CC))
            val after = look(style, Color(0xFFCC4422))
            val fresh = edgesOf { Box(Modifier.fillMaxSize().sidewaysWall(after, animationsOn = false)) }
            val shown = mutableStateOf(before)
            val scene = scene { Box(Modifier.fillMaxSize().sidewaysWall(shown.value, animationsOn = false)) }
            try {
                assertNotEquals(fresh, scene.settledEdges(), "$style: two covers, two walls")
                shown.value = after
                // One frame notices the new color, the next one draws it.
                scene.edges(6)
                assertEquals(fresh, scene.edges(7), "$style")
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun awayFromTheRailThePlainPageColorIsThere() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            val look = look(style)
            val plain = edgesOf { Box(Modifier.fillMaxSize().sidewaysWall(look, animationsOn = false) { 0f }) }
            assertEquals(List(6) { look.background.toArgb() }, plain, "$style")
        }
    }
}
