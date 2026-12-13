/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T72: the pure numbers behind style B's Floating panels web: the six places, the depth projection, and the rule that a
 * name or fact is never under its own cover or a panel drawn in front. Scene coordinates are the mockup's 392 x 540 box.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FloatingPanelsTest {
    private fun artist(
        id: String,
        title: String = id.replaceFirstChar { it.uppercase() },
    ) = ArtistItem(id = id, title = title, thumbnail = null)

    private fun stop(around: Int = 5) =
        WebStop(
            centre = artist("lead", "Lead Artist"),
            around = List(around) { index -> artist("a$index", "Artist $index") },
        )

    private fun facts(panels: List<FloatingPanel>) =
        panels.associate { panel ->
            panel.artistId to
                when {
                    panel.centre -> "You play them most"
                    panel.artistId == "a0" -> "3 known"
                    panel.artistId == "a1" -> "12 songs you know"
                    panel.artistId == "a2" -> "New to you"
                    panel.artistId == "a3" -> "Similar to The Extremely Long Artist Name Here"
                    else -> "1 known"
                }
        }

    @Test
    fun sixPanelsTakeTheMockupsPlaces() {
        val panels = floatingPanels(stop()).panels
        assertEquals(listOf("lead", "a0", "a1", "a2", "a3", "a4"), panels.map { it.artistId })
        assertEquals(listOf(true, false, false, false, false, false), panels.map { it.centre })
        assertEquals(listOf(false, false, true, false, true, false), panels.map { it.dark })
        // The mockup's HERO and SL, projected by the 900 perspective about (196, 226.8).
        assertEquals(11.909f, panels[0].box.left, 0.01f)
        assertEquals(31.664f, panels[0].box.top, 0.01f)
        assertEquals(241.364f, panels[0].box.width, 0.01f)
        assertEquals(310.909f, panels[0].box.height, 0.01f)
        assertEquals(257.875f, panels[1].box.left, 0.01f)
        assertEquals(14.175f, panels[1].box.top, 0.01f)
        assertEquals(270.483f, panels[2].box.left, 0.01f)
        assertEquals(153.559f, panels[2].box.top, 0.01f)
        assertEquals(183.143f, panels[3].box.left, 0.01f)
        assertEquals(296.657f, panels[3].box.top, 0.01f)
        assertEquals(5.412f, panels[4].box.left, 0.01f)
        assertEquals(359.365f, panels[4].box.top, 0.01f)
        assertEquals(187.910f, panels[5].box.left, 0.01f)
        assertEquals(426.216f, panels[5].box.top, 0.01f)
    }

    @Test
    fun everyPanelAndItsTextStayInsideTheBlock() {
        val facts = facts(floatingPanels(stop()).panels)
        for (fontScale in listOf(1f, 1.3f)) {
            for (panel in floatingPanels(stop(), facts, fontScale).panels) {
                val box = panel.box
                assertTrue(box.left >= 0f, "${panel.artistId} leaves the left edge")
                assertTrue(box.right <= FLOATING_ORIGIN_X * 2f, "${panel.artistId} leaves the right edge")
                assertTrue(box.top >= 0f, "${panel.artistId} leaves the top")
                assertTrue(box.bottom <= FLOATING_SCENE_HEIGHT, "${panel.artistId} leaves the scene")
                assertTrue(box.left + FLOATING_SCENE_TOP >= 0f)
                assertTrue(box.top + FLOATING_SCENE_TOP <= FLOATING_PART_HEIGHT)
                for (text in panel.texts) {
                    assertTrue(text.left >= box.left - 0.01f, "${panel.artistId}'s text leaves its panel")
                    assertTrue(text.right <= box.right + 0.01f, "${panel.artistId}'s text leaves its panel")
                    assertTrue(text.top >= box.top - 0.01f, "${panel.artistId}'s text leaves its panel")
                    assertTrue(text.bottom <= box.bottom + 0.01f, "${panel.artistId}'s text leaves its panel")
                }
                assertTrue(panel.cover.left >= box.left - 0.01f)
                assertTrue(panel.cover.right <= box.right + 0.01f)
                assertTrue(panel.cover.bottom <= box.bottom + 0.01f)
            }
        }
    }

    @Test
    fun textIsNeverUnderItsCoverOrAPanelInFront() {
        val facts = facts(floatingPanels(stop()).panels)
        for (fontScale in listOf(1f, 1.3f)) {
            val layout = floatingPanels(stopWithLongNames(), facts, fontScale)
            for (panel in layout.panels) {
                for (text in panel.texts) {
                    assertFalse(text.overlaps(panel.cover), "${panel.artistId}'s text is under its cover at $fontScale")
                    for (front in layout.above(panel)) {
                        assertFalse(
                            text.overlaps(front.box),
                            "${panel.artistId}'s text is under ${front.artistId}'s panel at $fontScale",
                        )
                    }
                }
            }
        }
    }

    private fun stopWithLongNames() =
        WebStop(
            centre = artist("lead", "The Extremely Long Artist Name Here"),
            around =
                listOf(
                    artist("a0", "The Extremely Long Artist Name Here"),
                    artist("a1", "A Second Very Long Artist Name Here"),
                    artist("a2", "New"),
                    artist("a3", "Another Extremely Long Artist Name Here"),
                    artist("a4", "Northbound Choir And The Long Name"),
                ),
        )

    @Test
    fun everyPanelIsAtLeast48dpsWideAndTall() {
        for (around in 1..5) {
            for (panel in floatingPanels(stop(around)).panels) {
                assertTrue(panel.box.width >= 48f, "${panel.artistId} is too narrow")
                assertTrue(panel.box.height >= 48f, "${panel.artistId} is too short")
            }
        }
    }

    @Test
    fun fewerPanelsLeaveNoEmptyPlace() {
        val two = floatingPanels(stop(2)).panels
        assertEquals(listOf("lead", "a0", "a1"), two.map { it.artistId })
        assertEquals(FLOATING_HERO, two[0].place)
        assertEquals(FLOATING_AROUND[0], two[1].place)
        assertEquals(FLOATING_AROUND[1], two[2].place)
        val one = floatingPanels(stop(1)).panels
        assertEquals(listOf("lead", "a0"), one.map { it.artistId })
        assertEquals(one[1].place, two[1].place)
    }

    @Test
    fun aLongThreeKnownFactShrinksTheSmallCoverRatherThanCoveringIt() {
        val panels = floatingPanels(stop(), facts(floatingPanels(stop()).panels), fontScale = 1.3f).panels
        val narrow = panels.first { it.artistId == "a0" }
        assertTrue(narrow.cover.width < 64f, "the narrow panel's cover did not shrink")
        for (panel in panels) {
            for (text in panel.texts) {
                assertFalse(text.overlaps(panel.cover), "${panel.artistId}'s text is under its cover")
            }
        }
    }

    @Test
    fun theBigNameFitsItsPanelAndKeepsAFloor() {
        assertEquals(42f, floatingHeroNameSp("Alpha"), 0.01f)
        assertEquals(28f, floatingHeroNameSp("AReallyVeryLongArtistNameThatKeepsGoing"), 0.01f)
        assertTrue(floatingHeroNameSp("AReallyVeryLongArtistNameThatKeepsGoing", 1.3f) <= 28f)
        assertTrue(floatingHeroNameSp("The Extremely Long Artist Name Here", 1.3f) < 42f)
    }

    @Test
    fun aPanelWithoutAFactHasOneTextBox() {
        val panels = floatingPanels(stop(1), emptyMap()).panels
        assertTrue(panels.all { it.fact == null })
        assertEquals(1, panels[1].texts.size)
        val withFact = floatingPanels(stop(1), mapOf("a0" to "3 known")).panels
        assertEquals(2, withFact[1].texts.size)
    }
}
