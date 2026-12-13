/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T72: the pure numbers behind style B's Floating panels web: the six places, the depth projection, the text sizes on a
 * narrower phone, and the rule that a name or fact is never under its own cover or a panel drawn in front. Scene
 * coordinates are the mockup's 392 x 540 box.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FloatingPanelsTest {
    private val widths = listOf(320f, 360f, 392f)
    private val fontScales = listOf(1f, 1.3f)

    private fun artist(
        id: String,
        title: String = id.replaceFirstChar { it.uppercase() },
    ) = ArtistItem(id = id, title = title, thumbnail = null)

    private fun stop(around: Int = 5) =
        WebStop(
            centre = artist("lead", "Lead Artist"),
            around = List(around) { index -> artist("a$index", "Artist $index") },
        )

    /** The facts the app really produces: the mockup's "played most" line and "similar to" or "like" the centre. */
    private fun facts(centreName: String = "Lead Artist"): (FloatingPlace, Boolean, ArtistItem) -> String? =
        { place, centre, _ ->
            when {
                centre -> "You play them most"
                place.width < 130f -> "Like $centreName"
                else -> "Similar to $centreName"
            }
        }

    @Test
    fun sixPanelsTakeTheMockupsPlaces() {
        val panels = floatingPanels(stop(), factFor = facts())
        assertEquals(listOf("lead", "a0", "a1", "a2", "a3", "a4"), panels.map { it.artistId })
        assertEquals(listOf(true, false, false, false, false, false), panels.map { it.centre })
        assertEquals(listOf(false, false, true, false, true, false), panels.map { it.dark })
        // The mockup's HERO and SL, projected by the 900 perspective about (196, 226.8). The second, third and last
        // places are a few units apart from the mockup's own to keep the panels clear of each other.
        assertEquals(11.909f, panels[0].box.left, 0.01f)
        assertEquals(31.664f, panels[0].box.top, 0.01f)
        assertEquals(241.364f, panels[0].box.width, 0.01f)
        assertEquals(310.909f, panels[0].box.height, 0.01f)
        assertEquals(257.875f, panels[1].box.left, 0.01f)
        assertEquals(14.175f, panels[1].box.top, 0.01f)
        assertEquals(270.483f, panels[2].box.left, 0.01f)
        assertEquals(157.697f, panels[2].box.top, 0.01f)
        assertEquals(187.429f, panels[3].box.left, 0.01f)
        assertEquals(296.657f, panels[3].box.top, 0.01f)
        assertEquals(5.412f, panels[4].box.left, 0.01f)
        assertEquals(359.365f, panels[4].box.top, 0.01f)
        assertEquals(187.910f, panels[5].box.left, 0.01f)
        assertEquals(434.306f, panels[5].box.top, 0.01f)
    }

    @Test
    fun textScalesWithThePhoneWidth() {
        val at392 = floatingScreenText(21f, centre = false, widthScale = 1f)
        val at320 = floatingScreenText(21f, centre = false, widthScale = 320f / 392f)
        assertEquals(21f, at392.nameSp, 0.001f)
        assertEquals(12.5f, at392.factSp, 0.001f)
        assertEquals(21f * 320f / 392f, at320.nameSp, 0.001f)
        assertEquals(12.5f * 320f / 392f, at320.factSp, 0.001f)
        assertEquals(21f * FLOATING_NAME_LINE * 320f / 392f, at320.nameLineSp, 0.001f)
    }

    @Test
    fun everyPanelAndItsTextFitOnEveryPhoneWidth() {
        val facts = facts()
        for (width in widths) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            for (fontScale in fontScales) {
                for (panel in floatingPanels(stop(), fontScale, facts)) {
                    val box = panel.box
                    assertTrue(box.left * scale >= 0f, "${panel.artistId} leaves the left edge at $width")
                    assertTrue(box.right * scale <= width, "${panel.artistId} leaves the right edge at $width")
                    assertTrue(box.top * scale >= 0f, "${panel.artistId} leaves the top at $width")
                    assertTrue(box.bottom * scale <= FLOATING_SCENE_HEIGHT * scale, "${panel.artistId} leaves the scene")
                    assertTrue(
                        (box.top + FLOATING_SCENE_TOP) * scale <= FLOATING_PART_HEIGHT * scale,
                        "${panel.artistId} leaves the block at $width",
                    )
                    for (text in listOfNotNull(panel.name, panel.fact)) {
                        assertTrue(text.left * scale >= box.left * scale - 0.01f)
                        assertTrue(text.right * scale <= box.right * scale + 0.01f)
                        assertTrue(text.top * scale >= box.top * scale - 0.01f)
                        assertTrue(text.bottom * scale <= box.bottom * scale + 0.01f)
                    }
                    assertTrue(panel.cover.left * scale >= box.left * scale - 0.01f)
                    assertTrue(panel.cover.right * scale <= box.right * scale + 0.01f)
                    assertTrue(panel.cover.bottom * scale <= box.bottom * scale + 0.01f)

                    // The text drawn at this width and font must fit the box the layout reserved for it. The panel's
                    // depth scales the text together with the box.
                    val text = floatingScreenText(panel.nameSp, panel.centre, scale)
                    val depth = floatingDepthScale(panel.place.depth)
                    val nameHeight = panel.nameLines * text.nameLineSp * fontScale * depth
                    assertTrue(
                        nameHeight <= panel.name.height * scale + 0.01f,
                        "${panel.artistId}'s name does not fit at $width and $fontScale",
                    )
                    panel.fact?.let { fact ->
                        val factHeight = panel.factLines * text.factLineSp * fontScale * depth
                        assertTrue(
                            factHeight <= fact.height * scale + 0.01f,
                            "${panel.artistId}'s fact does not fit at $width and $fontScale",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun textIsNeverUnderItsCoverOrAPanelInFrontOnEveryPhoneWidth() {
        for (width in widths) {
            for (fontScale in fontScales) {
                val layout = floatingPanels(stopWithLongNames(), fontScale, facts("The Extremely Long Artist Name Here"))
                for (panel in layout) {
                    for (text in listOfNotNull(panel.name, panel.fact)) {
                        assertFalse(
                            text.overlaps(panel.cover),
                            "${panel.artistId}'s text is under its cover at $width and $fontScale",
                        )
                        for (front in layout.filter { it.place.depth > panel.place.depth }) {
                            assertFalse(
                                text.overlaps(front.box),
                                "${panel.artistId}'s text is under ${front.artistId}'s panel at $width and $fontScale",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun smallPanelsKeepAVisibleGapOnEveryPhoneWidth() {
        for (width in widths) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            val around = floatingPanels(stop(), factFor = facts()).drop(1)
            for (i in around.indices) {
                for (j in i + 1 until around.size) {
                    val gap = gap(around[i].box, around[j].box) * scale
                    assertTrue(
                        gap >= 8f,
                        "${around[i].artistId} and ${around[j].artistId} are ${gap}dp apart at $width",
                    )
                }
            }
        }
    }

    /** The nearest distance between two boxes that do not overlap, in design units. */
    private fun gap(
        a: FloatingRect,
        b: FloatingRect,
    ): Float {
        val dx = maxOf(0f, a.left - b.right, b.left - a.right)
        val dy = maxOf(0f, a.top - b.bottom, b.top - a.bottom)
        return maxOf(dx, dy)
    }

    @Test
    fun everyPanelIsAtLeast48dpsWideAndTallOnEveryPhoneWidth() {
        for (width in widths) {
            val scale = width / (FLOATING_ORIGIN_X * 2f)
            for (around in 1..5) {
                for (panel in floatingPanels(stop(around), factFor = facts())) {
                    assertTrue(panel.box.width * scale >= 48f, "${panel.artistId} is too narrow at $width")
                    assertTrue(panel.box.height * scale >= 48f, "${panel.artistId} is too short at $width")
                }
            }
        }
    }

    @Test
    fun fewerPanelsLeaveNoEmptyPlace() {
        val two = floatingPanels(stop(2), factFor = facts())
        assertEquals(listOf("lead", "a0", "a1"), two.map { it.artistId })
        assertEquals(FLOATING_HERO, two[0].place)
        assertEquals(FLOATING_AROUND[0], two[1].place)
        assertEquals(FLOATING_AROUND[1], two[2].place)
        val one = floatingPanels(stop(1), factFor = facts())
        assertEquals(listOf("lead", "a0"), one.map { it.artistId })
        assertEquals(one[1].place, two[1].place)
    }

    @Test
    fun aLongRealFactShrinksTheSmallCoverRatherThanCoveringIt() {
        val panels = floatingPanels(stop(), 1.3f, facts("The Extremely Long Artist Name Here"))
        val narrow = panels.first { it.artistId == "a0" }
        assertTrue(narrow.cover.width < 64f, "the narrow panel's cover did not shrink")
        for (panel in panels) {
            for (text in listOfNotNull(panel.name, panel.fact)) {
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
        val panels = floatingPanels(stop(1)) { _, _, _ -> null }
        assertTrue(panels.all { it.fact == null && it.factText == null })
        assertEquals(1, listOfNotNull(panels[1].name, panels[1].fact).size)
        val withFact = floatingPanels(stop(1), factFor = facts())
        assertEquals(2, listOfNotNull(withFact[1].name, withFact[1].fact).size)
        assertEquals("Like Lead Artist", withFact[1].factText)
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
}
