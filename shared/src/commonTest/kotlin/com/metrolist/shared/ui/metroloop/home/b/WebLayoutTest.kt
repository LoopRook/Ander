/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T52: the pure numbers behind the web: one centre cover, up to five around it, all inside the web's 392 x 404 area.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebLayoutTest {
    private fun artist(id: String) = ArtistItem(id = id, title = id.replaceFirstChar { it.uppercase() }, thumbnail = null)

    @Test
    fun fiveAroundTakeTheMockupPlaces() {
        val stop = WebStop(artist("lead"), listOf(artist("a"), artist("b"), artist("c"), artist("d"), artist("e")))
        val nodes = webNodes(stop)
        assertEquals(6, nodes.size)
        assertEquals(WebNode("lead", 196f, 184f, 1.22f, centre = true), nodes[0])
        assertEquals(
            listOf(
                WebNode("a", 196f, 42f, 0.6f, centre = false),
                WebNode("b", 328f, 140f, 0.6f, centre = false),
                WebNode("c", 290f, 318f, 0.6f, centre = false),
                WebNode("d", 102f, 318f, 0.6f, centre = false),
                WebNode("e", 64f, 140f, 0.6f, centre = false),
            ),
            nodes.drop(1),
        )
    }

    @Test
    fun fewerThanFiveLeaveNoEmptyNode() {
        val two = webNodes(WebStop(artist("lead"), listOf(artist("a"), artist("b"))))
        assertEquals(listOf("lead", "a", "b"), two.map { it.artistId })
        val one = webNodes(WebStop(artist("lead"), listOf(artist("a"))))
        assertEquals(listOf("lead", "a"), one.map { it.artistId })
        assertEquals(two[1], one[1])
        assertEquals(listOf("lead"), webNodes(WebStop(artist("lead"), emptyList())).map { it.artistId })
    }

    @Test
    fun theCentreIsNeverAlsoAround() {
        val nodes = webNodes(WebStop(artist("lead"), listOf(artist("a"), artist("lead"), artist("b"))))
        assertEquals(listOf("lead", "a", "b"), nodes.map { it.artistId })
        // A dropped repeat leaves no gap: the next artist still takes the second place.
        assertEquals(WebNode("b", 328f, 140f, 0.6f, centre = false), nodes[2])
    }

    @Test
    fun everyNodeStaysOnScreen() {
        val around = List(5) { artist("a$it") }
        for (node in webNodes(WebStop(artist("lead"), around))) {
            val half = WEB_NODE_SIZE * node.scale / 2f
            assertTrue(node.x - half >= 0f, "${node.artistId} leaves the left edge")
            assertTrue(node.x + half <= 392f, "${node.artistId} leaves the right edge")
            assertTrue(node.y - half >= 0f, "${node.artistId} leaves the top")
            assertTrue(node.y + half <= 404f, "${node.artistId} leaves the bottom")
        }
    }

    @Test
    fun aNameIsCentredOnItsCoverAndNoWiderThan120() {
        val nodes = webNodes(WebStop(artist("lead"), List(5) { artist("a$it") }))
        for (node in nodes.filter { !it.centre }) {
            val rect = webLabelRect(node.x, node.y, node.scale)
            assertEquals(node.x, rect.left + rect.width / 2f, 0.001f)
            assertTrue(rect.width <= 120f)
            // Under the cover: below its bottom edge, and not further than a name's height from it.
            val coverBottom = node.y + WEB_NODE_SIZE * node.scale / 2f
            assertTrue(rect.top > coverBottom && rect.top < coverBottom + 12f)
        }
        assertEquals(140f + 43.2f, webLabelRect(328f, 140f, 0.6f).top, 0.01f)
    }

    @Test
    fun theTappedCoverGoesToTheMiddleAtOnceAndTheRestAreLeftOut() {
        val nodes = webNodes(WebStop(artist("lead"), listOf(artist("a"), artist("b"))))
        val moved = optimisticWebNodes(nodes, "b")
        assertEquals(listOf(WebNode("b", 196f, 184f, 1.22f, centre = true)), moved)
        assertEquals(nodes, optimisticWebNodes(nodes, "nobody"))
    }

    private fun length(
        out: FloatArray,
        count: Int,
    ): Float {
        var total = 0f
        for (i in 0 until count) total += hypot(out[i * 4 + 2] - out[i * 4], out[i * 4 + 3] - out[i * 4 + 1])
        return total
    }

    @Test
    fun theLineStartsEmptyAndGrowsClockwiseFromTheTopLeft() {
        val out = FloatArray(16)
        assertEquals(0, fillEdgeLine(out, 200f, 100f, 2.5f, 0f))
        assertEquals(0, fillEdgeLine(out, 200f, 100f, 2.5f, -1f))
        assertEquals(1, fillEdgeLine(out, 200f, 100f, 2.5f, 0.05f))
        assertEquals(2.5f, out[0], 0.001f)
        assertEquals(2.5f, out[1], 0.001f)
        assertEquals(2.5f, out[3], 0.001f)
        assertTrue(out[2] > 2.5f)
    }

    @Test
    fun theLineLengthIsTheShareOfTheEdgeAndNeverShrinks() {
        val out = FloatArray(16)
        val w = 240f
        val h = 160f
        val inset = 2.5f
        val perimeter = 2f * ((w - inset * 2f) + (h - inset * 2f))
        var last = 0f
        for (step in 1..40) {
            val p = step / 40f
            val count = fillEdgeLine(out, w, h, inset, p)
            val drawn = length(out, count)
            assertEquals(p * perimeter, drawn, 0.01f)
            assertTrue(drawn >= last - 0.001f, "the line shrank at $p")
            last = drawn
            for (i in 0 until count) {
                for (k in 0..1) {
                    assertTrue(out[i * 4 + k * 2] in inset - 0.001f..w - inset + 0.001f, "the line leaves the box sideways")
                    assertTrue(out[i * 4 + k * 2 + 1] in inset - 0.001f..h - inset + 0.001f, "the line leaves the box")
                }
            }
        }
    }

    @Test
    fun aFullLineRunsRoundAllFourSidesAndBackToTheStart() {
        val out = FloatArray(16)
        assertEquals(4, fillEdgeLine(out, 200f, 100f, 2.5f, 1f))
        assertEquals(4, fillEdgeLine(out, 200f, 100f, 2.5f, 7f))
        assertEquals(out[0], out[14], 0.001f)
        assertEquals(out[1], out[15], 0.001f)
        for (i in 1..3) {
            assertEquals(out[(i - 1) * 4 + 2], out[i * 4], 0.001f)
            assertEquals(out[(i - 1) * 4 + 3], out[i * 4 + 1], 0.001f)
        }
        assertTrue(abs(out[1] - out[3]) < 0.001f && out[2] > out[0])
        assertTrue(abs(out[4] - out[6]) < 0.001f && out[7] > out[5])
        assertTrue(abs(out[9] - out[11]) < 0.001f && out[10] < out[8])
        assertTrue(abs(out[12] - out[14]) < 0.001f && out[15] < out[13])
    }

    @Test
    fun aBoxTooSmallForTheStrokeDrawsNothing() {
        val out = FloatArray(16)
        assertEquals(0, fillEdgeLine(out, 4f, 100f, 2.5f, 1f))
        assertEquals(0, fillEdgeLine(out, 100f, 4f, 2.5f, 1f))
    }

    @Test
    fun theFullSongBarGrowsAlongTheBottomAndIsClamped() {
        assertEquals(0f, fullSongBarWidth(240f, 0f), 0.001f)
        assertEquals(120f, fullSongBarWidth(240f, 0.5f), 0.001f)
        assertEquals(240f, fullSongBarWidth(240f, 3f), 0.001f)
        assertEquals(0f, fullSongBarWidth(240f, -1f), 0.001f)
        assertTrue(WEB_LINE_LOADING in 0.001f..0.05f, "the loading line must only be a faint start")
    }
}
