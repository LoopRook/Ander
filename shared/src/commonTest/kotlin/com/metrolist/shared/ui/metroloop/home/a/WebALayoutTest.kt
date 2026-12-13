/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T62: style A's web numbers against the measurements (research/style-a-measurements.md section 7). Names here are
 * invented: the five places, the round scale, the name under an outer cover and the nudge's two waits.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.b.WebNode
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebALayoutTest {
    private fun artist(id: String) = ArtistItem(id = id, title = id.replaceFirstChar { it.uppercase() }, thumbnail = null)

    private val stop = WebStop(artist("lead"), listOf(artist("a"), artist("b"), artist("c"), artist("d"), artist("e")))

    @Test
    fun theCoversTakeTheMockupsFivePlacesAndScales() {
        assertEquals(
            listOf(
                WebNode("lead", 196f, 184f, 1.22f, centre = true),
                WebNode("a", 196f, 42f, 0.6f, centre = false),
                WebNode("b", 328f, 140f, 0.6f, centre = false),
                WebNode("c", 290f, 318f, 0.6f, centre = false),
                WebNode("d", 102f, 318f, 0.6f, centre = false),
                WebNode("e", 64f, 140f, 0.6f, centre = false),
            ),
            webASlots(stop),
        )
        // Fewer than five close up, and a cover with no artist is left out.
        assertEquals(listOf("lead", "a"), webASlots(WebStop(artist("lead"), listOf(artist("a")))).map { it.artistId })
        assertEquals(
            listOf("lead", "e"),
            webASlots(WebStop(artist("lead"), listOf(artist(""), artist("lead"), artist("e")))).map { it.artistId },
        )
    }

    @Test
    fun namesSitCentredUnderOuterCoversAndLongOnesStayOnThePage() {
        for (node in webASlots(stop).filter { !it.centre }) {
            val rect = webALabelRect(node.x, node.y, node.scale)
            assertEquals(WEB_A_LABEL_WIDTH, rect.width)
            assertEquals(node.x, rect.left + rect.width / 2f, 0.001f)
            // Under the cover, and inside the page: a longer name is ellipsized, never clipped by the screen edge.
            val coverBottom = node.y + 124f * node.scale / 2f
            assertTrue(rect.top > coverBottom, "${node.artistId}'s name overlaps its cover")
            assertTrue(rect.left >= 0f, "${node.artistId}'s name leaves the left edge")
            assertTrue(rect.left + rect.width <= 392f, "${node.artistId}'s name leaves the right edge")
        }
    }

    @Test
    fun theNudgeWaitsPointTwoSecondsThenFourAndNeverComesAfterUse() {
        assertEquals(200L, webANudgeDelayMs(pulsesShown = 0, used = false))
        assertEquals(4000L, webANudgeDelayMs(pulsesShown = 1, used = false))
        assertNull(webANudgeDelayMs(pulsesShown = 2, used = false))
        assertNull(webANudgeDelayMs(pulsesShown = 0, used = true))
        assertNull(webANudgeDelayMs(pulsesShown = 1, used = true))
    }

    @Test
    fun theNudgeStaggersTheOuterCoversNinetyMillisecondsApart() {
        assertEquals(listOf(0L, 90L, 180L, 270L, 360L), List(5) { webANudgeStaggerMs(it) })
        assertEquals(0L, webANudgeStaggerMs(-1))
    }

    @Test
    fun theNudgeStartsOnlyWhenTheWebIsMostlyInView() {
        // The web part: y 1702.8, 546 tall until part 6. On an 800 unit screen it is fully there when it starts.
        assertEquals(1f, webAVisibleFraction(top = 1702.8f, height = 546f, scroll = 1702.8f, viewport = 800f))
        // Only its first 35 per cent on screen is exactly the nudge's threshold.
        assertEquals(
            0.35f,
            webAVisibleFraction(top = 1702.8f, height = 546f, scroll = 1702.8f + 546f * 0.65f, viewport = 800f),
            0.001f,
        )
        assertEquals(0f, webAVisibleFraction(top = 1702.8f, height = 546f, scroll = 2300f, viewport = 800f))
    }

    @Test
    fun aWebThatMovedDownIsNotVisibleAtTheOldPlace() {
        // The failure M1 describes: a stale top of 500 says enough of the web is on screen at scroll 0, the real top does not.
        assertTrue(
            webAVisibleFraction(top = 500f, height = 546f, scroll = 0f, viewport = 800f) >=
                WEB_A_NUDGE_VIEWPORT_FRACTION,
        )
        assertEquals(0f, webAVisibleFraction(top = 1702.8f, height = 546f, scroll = 0f, viewport = 800f))
    }
}
