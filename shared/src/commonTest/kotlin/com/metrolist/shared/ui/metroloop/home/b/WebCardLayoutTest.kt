/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T89: the pure numbers behind Slate's song card, trail and the line round the big panel. Invented data only.
 */

package com.metrolist.shared.ui.metroloop.home.b

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebCardLayoutTest {
    private val widths = listOf(320f, 360f, 392f, 412f)

    @Test
    fun cardAndTrailFollowTheSceneInOrder() {
        assertEquals(682f, WEB_CARD_TOP, 0.001f)
        assertEquals(WEB_CARD_TOP + WEB_CARD_HEIGHT + 8f, WEB_TRAIL_TOP, 0.001f)
        assertEquals(WEB_TRAIL_TOP + WEB_TRAIL_HEIGHT, WEB_PART_HEIGHT, 0.001f)
        assertEquals(904f, WEB_PART_HEIGHT, 0.001f)
        assertTrue(WEB_CARD_SIDE >= 16f && WEB_CARD_SIDE + WEB_CARD_WIDTH <= 392f - 16f, "the card is too near the edge")
    }

    @Test
    fun cardPartsStayInsideAndDoNotOverlap() {
        val card = WebCardBox(0f, 0f, WEB_CARD_WIDTH, WEB_CARD_HEIGHT)
        val l = WebCardLayout
        val parts = listOf(l.title, l.artist, l.heart, l.fullSongRoom)
        for (part in parts) {
            assertTrue(part.left >= card.left && part.right <= card.right, "$part leaves the card sideways")
            assertTrue(part.top >= card.top && part.bottom <= card.bottom, "$part leaves the card")
        }
        for (i in parts.indices) {
            for (j in i + 1 until parts.size) {
                val a = parts[i]
                val b = parts[j]
                val apart = a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top
                assertTrue(apart, "${parts[i]} and ${parts[j]} overlap")
            }
        }
        // The Full song button's usual box sits inside the room it may grow into.
        assertTrue(l.fullSong.left >= l.fullSongRoom.left && l.fullSong.bottom == l.fullSongRoom.bottom)
        assertTrue(l.fullSong.top >= l.fullSongRoom.top)
    }

    @Test
    fun everyTapTargetIsAtLeast48DpAtEveryWidth() {
        val l = WebCardLayout
        for (width in widths) {
            val scale = width / HOME_B_DESIGN_WIDTH
            val targets =
                listOf(
                    l.artist.width to l.artist.height,
                    l.heart.width to l.heart.height,
                    l.fullSong.width to l.fullSong.height,
                    WEB_TRAIL_TILE_WIDTH to WEB_TRAIL_TILE_HEIGHT,
                )
            for ((w, h) in targets) {
                assertTrue(webTargetDp(w, scale) >= 48f, "a target is only ${webTargetDp(w, scale)}dp wide at $width")
                assertTrue(webTargetDp(h, scale) >= 48f, "a target is only ${webTargetDp(h, scale)}dp tall at $width")
            }
        }
        assertEquals(48f, webTargetDp(40f, 0.8f), 0.001f)
        assertEquals(60f, webTargetDp(60f, 1f), 0.001f)
    }

    @Test
    fun theTitleUsesTwoLinesUntilLargeTextNeedsTheRoomAndThenOne() {
        assertEquals(2, webCardTitleLines(1f))
        assertEquals(2, webCardTitleLines(1.3f))
        assertEquals(1, webCardTitleLines(2f))
        // The lines it allows always fit the box it has.
        for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) {
            val lines = webCardTitleLines(scale)
            assertTrue(lines == 1 || lines * WEB_CARD_TITLE_SP * WEB_CARD_TITLE_LINE * scale <= WebCardLayout.title.height + 0.001f)
        }
    }

    @Test
    fun theFullSongLabelFitsTwoLinesInTheRoomAtTheLargestText() {
        val room = WebCardLayout.fullSongRoom.height
        assertTrue(2 * WEB_CARD_BUTTON_SP * WEB_CARD_BUTTON_LINE * 2f <= room, "two lines of the label do not fit at 200 %")
    }

    // ---- the line round the big panel ----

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
        // A little progress is a short piece of the top edge, starting inside the top left corner.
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
        // The last part ends where the first starts.
        assertEquals(out[0], out[14], 0.001f)
        assertEquals(out[1], out[15], 0.001f)
        // Each part starts where the one before it ends.
        for (i in 1..3) {
            assertEquals(out[(i - 1) * 4 + 2], out[i * 4], 0.001f)
            assertEquals(out[(i - 1) * 4 + 3], out[i * 4 + 1], 0.001f)
        }
        // The sides are the top, right, bottom and left, in that order.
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
