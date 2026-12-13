/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T76: the slim list's scenes and the one flat caught-up panel in style B, measured at real phone widths and text sizes.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowStatus
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastShowsLayoutTest {
    private val widths = listOf(320f, 360f, 392f)
    private val fonts = listOf(1.0f, 1.3f)

    private fun statuses(
        waiting: Int,
        caught: Int,
        name: String = "Show",
    ) = List(waiting) { ShowStatus(PodcastItem("w$it", name, null), 1, 20, false) } +
        List(caught) { ShowStatus(PodcastItem("c$it", name, null), 0, null, false) }

    private fun metrics(
        width: Float,
        font: Float,
    ) = ShowsMetrics(width / 392f, font)

    @Test
    fun noShowsHaveNoPart() {
        assertNull(podcastShowsHeight(emptyList()))
        assertTrue(podcastShowsScenes(0, 0).isEmpty())
    }

    @Test
    fun rowsFillScenesOfAtMostEightAndTheLastSceneTakesTheRest() {
        val scenes = podcastShowsScenes(19, 0)
        assertEquals(listOf(8, 8, 3), scenes.map { (it as ShowsScene.Rows).count })
        assertEquals(listOf(0, 8, 16), scenes.map { (it as ShowsScene.Rows).first })
        assertEquals(8 * 64f + 16f, scenes[0].height)
        assertEquals(3 * 64f + 16f, scenes[2].height)
        assertEquals(80f, scenes[0].top)
        assertEquals(80f + 528f, scenes[1].top)
        assertEquals(80f + 528f + 528f, scenes[2].top)
    }

    @Test
    fun exactlyEightRowsAreOneSceneAndNineAreTwo() {
        assertEquals(1, podcastShowsScenes(8, 0).size)
        assertEquals(2, podcastShowsScenes(9, 0).size)
        assertEquals(1, podcastShowsScenes(1, 0).size)
    }

    @Test
    fun theCaughtUpPanelIsAlwaysOneScenePlacedLastWhateverTheCount() {
        for (waiting in listOf(0, 1, 7, 8, 9, 19)) {
            for (caught in listOf(1, 2, 6, 19, 40)) {
                val scenes = podcastShowsScenes(waiting, caught)
                assertEquals(1, scenes.count { it is ShowsScene.Caught }, "waiting $waiting caught $caught")
                assertTrue(scenes.last() is ShowsScene.Caught)
            }
        }
        assertEquals(0, podcastShowsScenes(5, 0).count { it is ShowsScene.Caught })
    }

    @Test
    fun aCaughtUpSceneHasTheExactHeightOfItsTitleAndChipRows() {
        // Normal width and text: 12 + 17.5 + 4 + rows * 48 + gaps of 8 + 14 in the panel, 6 above it and 32 below.
        val one = podcastShowsScenes(0, 1).single() as ShowsScene.Caught
        assertEquals(12f + 17.5f + 4f + 48f + 14f, one.panelHeight, 0.01f)
        val four = podcastShowsScenes(0, 4).single() as ShowsScene.Caught
        assertEquals(12f + 17.5f + 4f + 2 * 48f + 8f + 14f, four.panelHeight, 0.01f)
        assertEquals(6f + four.panelHeight + 32f, four.height, 0.01f)
        assertEquals(80f, four.top)
        val forty = podcastShowsScenes(0, 40).single() as ShowsScene.Caught
        assertEquals(12f + 17.5f + 4f + 20 * 48f + 19 * 8f + 14f, forty.panelHeight, 0.01f)
    }

    @Test
    fun rowsAndChipsAreNeverUnder48DpAtAnyWidthOrTextSize() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                assertTrue(showsRowHeight(m) * m.scale >= 48f - 0.01f, "row $w $f")
                assertTrue(showsChipHeight(m) * m.scale >= 48f - 0.01f, "chip $w $f")
            }
        }
        // 56 units is 45.7 dp at 320, so the row grows to 48 dp there.
        assertEquals(48f / (320f / 392f), showsRowHeight(metrics(320f, 1f)), 0.01f)
        assertEquals(56f, showsRowHeight(metrics(392f, 1f)), 0.01f)
    }

    @Test
    fun theLayoutHeightGrowsWithTheTextSoNothingFallsPastThePageEnd() {
        for (w in widths) {
            val normal = podcastShowsHeight(statuses(10, 6), metrics(w, 1.0f))!!
            val large = podcastShowsHeight(statuses(10, 6), metrics(w, 1.3f))!!
            assertTrue(large >= normal, "width $w")
        }
        // Names never change the height: a long and a CJK name take the same rows as a short one.
        for (name in listOf("A", "A very long show name that cannot fit a chip at all", "非常に長い番組の名前がここに入ります")) {
            for (w in widths) {
                for (f in fonts) {
                    val m = metrics(w, f)
                    assertEquals(podcastShowsHeight(statuses(3, 6), m), podcastShowsHeight(statuses(3, 6, name), m))
                }
            }
        }
    }

    @Test
    fun sixCaughtUpShowsAreThreeRowsAtEveryWidthAndTextSize() {
        for (w in widths) {
            for (f in fonts) {
                val m = metrics(w, f)
                val scene = podcastShowsScenes(0, 6, m).single() as ShowsScene.Caught
                val expected =
                    12f + showsCaughtTitleHeight(m) + 4f + 3 * showsChipHeight(m) + 2 * 8f + 14f
                assertEquals(expected, scene.panelHeight, 0.01f, "$w $f")
            }
        }
    }

    @Test
    fun aHeldSlotNeverDrawsHalfAScene() {
        val scenes = podcastShowsScenes(19, 4)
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
