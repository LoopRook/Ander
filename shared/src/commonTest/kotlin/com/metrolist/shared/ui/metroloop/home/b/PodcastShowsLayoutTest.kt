/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the slim list's scenes and the one flat caught-up panel in style B. Names are invented.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastShowsLayoutTest {
    private fun names(count: Int) = List(count) { "Show $it" }

    private fun statuses(
        waiting: Int,
        caught: Int,
    ) = List(waiting) { ShowStatus(PodcastItem("w$it", "Waiting $it", null), 1, 20, false) } +
        List(caught) { ShowStatus(PodcastItem("c$it", "Caught $it", null), 0, null, false) }

    @Test
    fun noShowsHaveNoPart() {
        assertNull(podcastShowsHeight(emptyList()))
        assertTrue(podcastShowsScenes(0, emptyList()).isEmpty())
    }

    @Test
    fun rowsFillScenesOfAtMostEightAndTheLastSceneTakesTheRest() {
        val scenes = podcastShowsScenes(19, emptyList())
        assertEquals(listOf(8, 8, 3), scenes.map { (it as ShowsScene.Rows).count })
        assertEquals(listOf(0, 8, 16), scenes.map { (it as ShowsScene.Rows).first })
        assertEquals(8 * 64f + 16f, scenes[0].height)
        assertEquals(3 * 64f + 16f, scenes[2].height)
        // The scenes stack from the first row's place with no gap between them.
        assertEquals(PODCAST_LIST_ROWS_TOP, scenes[0].top)
        assertEquals(scenes[0].top + scenes[0].height, scenes[1].top)
        assertEquals(scenes[1].top + scenes[1].height, scenes[2].top)
    }

    @Test
    fun exactlyEightRowsAreOneSceneAndNineAreTwo() {
        assertEquals(1, podcastShowsScenes(8, emptyList()).size)
        assertEquals(2, podcastShowsScenes(9, emptyList()).size)
        assertEquals(1, podcastShowsScenes(1, emptyList()).size)
    }

    @Test
    fun theCaughtUpPanelIsAlwaysOneScenePlacedLastWhateverTheCount() {
        for (waiting in listOf(0, 1, 7, 8, 9, 19)) {
            for (caught in listOf(1, 2, 6, 19, 40)) {
                val scenes = podcastShowsScenes(waiting, names(caught))
                assertEquals(1, scenes.count { it is ShowsScene.Caught }, "waiting $waiting caught $caught")
                assertTrue(scenes.last() is ShowsScene.Caught)
            }
        }
        assertEquals(0, podcastShowsScenes(5, emptyList()).count { it is ShowsScene.Caught })
    }

    @Test
    fun nothingWaitingMeansOnlyTheCaughtUpPanel() {
        val scenes = podcastShowsScenes(0, names(4))
        assertEquals(1, scenes.size)
        assertEquals(PODCAST_LIST_ROWS_TOP, scenes[0].top)
    }

    @Test
    fun theCaughtUpPanelGrowsWithItsChipsAndFitsItsScene() {
        val few = podcastShowsScenes(0, names(2)).single() as ShowsScene.Caught
        val many = podcastShowsScenes(0, names(40)).single() as ShowsScene.Caught
        assertTrue(many.panelHeight > few.panelHeight)
        assertEquals(SHOWS_CAUGHT_PANEL_TOP + many.panelHeight + SHOWS_CAUGHT_SCENE_BOTTOM, many.height, 0.01f)
        // One chip: padding, title and a single 48 row.
        val one = podcastShowsScenes(0, names(1)).single() as ShowsScene.Caught
        assertEquals(12f + 17.5f + 4f + 48f + 14f, one.panelHeight, 0.01f)
    }

    @Test
    fun theWholePartIsTheHeadingThePlusEveryScene() {
        val list = statuses(waiting = 10, caught = 5)
        val scenes = podcastShowsScenes(list)
        val last = scenes.last()
        assertEquals(last.top + last.height, podcastShowsHeight(list)!!, 0.01f)
        assertEquals(2, scenes.count { it is ShowsScene.Rows })
        assertEquals(1, scenes.count { it is ShowsScene.Caught })
    }

    @Test
    fun aHeldSlotNeverDrawsHalfAScene() {
        val scenes = podcastShowsScenes(19, names(4))
        val firstEnd = scenes[0].top + scenes[0].height
        assertEquals(listOf(scenes[0]), showsScenesThatFit(scenes, firstEnd + 10f))
        assertEquals(scenes, showsScenesThatFit(scenes, scenes.last().top + scenes.last().height))
        assertTrue(showsScenesThatFit(scenes, firstEnd - 1f).isEmpty())
    }

    @Test
    fun rowsFloatAtTheMockupsDepthsAndRepeatEverySix() {
        assertEquals(listOf(0f, 10f, 4f, 12f, 2f, 8f, 0f, 10f), (0 until 8).map { showsRowDepth(it) })
    }

    @Test
    fun theFlatSceneTiltsAQuarterAsMuchAndNotAtAllWithAnimationsOff() {
        for (scroll in listOf(0f, 300f, 900f)) {
            val full = sceneTiltX(1200f, 240f, scroll, true)
            assertEquals(full * 0.25f, flatSceneTilt(1200f, 240f, scroll, true), 0.0001f)
        }
        assertEquals(0f, flatSceneTilt(1200f, 240f, 100f, false))
    }
}
