/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T71: the Petals web's geometry (research/ui-mockups/round17-web, Mural option 1), checked against the mockup's places,
 * sizes, chips and the nudge's two waits. Names here are invented.
 */

package com.metrolist.shared.ui.metroloop.home.a

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.metroloop.home.picks.WebStop
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebALayoutTest {
    private fun artist(
        id: String,
        title: String = id.replaceFirstChar { it.uppercase() },
    ) = ArtistItem(id = id, title = title, thumbnail = null)

    private val stop =
        WebStop(
            artist("lead", "Lowfield Choir"),
            listOf(
                artist("a", "Velvet Static"),
                artist("b", "Moss Quartet"),
                artist("c", "Second Window"),
                artist("d", "Ember Club"),
                artist("e", "Tidewater"),
            ),
        )

    @Test
    fun theCoversTakeThePetalsPlacesAndSizes() {
        val covers = petalsCovers(stop)
        assertEquals(listOf("lead", "a", "b", "c", "d", "e"), covers.map { it.artistId })
        assertEquals(listOf(196f, 64f, 330f, 340f, 62f, 250f), covers.map { it.x })
        assertEquals(listOf(205f, 62f, 62f, 262f, 300f, 346f), covers.map { it.y })
        assertEquals(listOf(236f, 108f, 116f, 96f, 104f, 112f), covers.map { it.size })
        assertEquals(listOf(true, false, false, false, false, false), covers.map { it.centre })
        // The middle cover is the biggest one, and a cover keeps the shape of its artist.
        assertTrue(covers.first().size > covers.drop(1).maxOf { it.size })
        covers.forEach { assertEquals(petalsShapeFor(it.artistId), it.shape) }
    }

    @Test
    fun fewerCoversCloseUpAndAnArtistIsNeverDrawnTwice() {
        assertEquals(listOf("lead", "a"), petalsCovers(WebStop(artist("lead"), listOf(artist("a")))).map { it.artistId })
        assertEquals(
            listOf("lead", "e"),
            petalsCovers(WebStop(artist("lead"), listOf(artist(""), artist("lead"), artist("e")))).map { it.artistId },
        )
    }

    @Test
    fun everyChipSitsInsideTheBlockAndNoCoverIsDrawnOverOne() {
        for (scale in listOf(1f, 1.3f)) {
            val layers = petalsLayers(stop, scale)
            layers.forEachIndexed { index, layer ->
                if (layer !is PetalsLayer.Chip) return@forEachIndexed
                val chip = layer.chip.rect
                val top = PETALS_STAGE_TOP + chip.top
                assertTrue(chip.left >= 0f, "${layer.chip.name} leaves the left edge")
                assertTrue(chip.right <= PETALS_BLOCK_WIDTH, "${layer.chip.name} leaves the right edge")
                assertTrue(top >= 0f, "${layer.chip.name} starts above the block")
                assertTrue(top + chip.height <= HOME_A_WEB_HEIGHT, "${layer.chip.name} runs past the block")
                // Nothing drawn after the chip may hide it.
                for (later in layers.drop(index + 1)) {
                    if (later is PetalsLayer.Cover) {
                        assertFalse(
                            chip.overlaps(
                                PetalsRect(
                                    later.cover.x - later.cover.size / 2f,
                                    PETALS_STAGE_TOP + later.cover.y - later.cover.size / 2f,
                                    later.cover.size,
                                    later.cover.size,
                                ),
                            ),
                            "${later.cover.artistId} is drawn over ${layer.chip.name}'s chip",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun chipsShowOrdinaryNamesInFullAtNormalAndLargeText() {
        // "Lowfield Choir" must read in full at 1.0x and 1.3x (the preview lost its first letters to a neighbour).
        for (scale in listOf(1f, 1.3f)) {
            val width = petalsChipWidth("Lowfield Choir", scale)
            assertTrue(width >= 14 * 8f * scale + 24f, "the chip is narrower than its text at $scale")
            assertTrue(width <= 150f * scale + 0.01f, "the chip is wider than the mockup's cap at $scale")
        }
        // A name longer than the chip may hold is ellipsized, not pushed off the block.
        val long = "The Longfield Community Choir of Somewhere Else"
        for (scale in listOf(1f, 1.3f)) {
            val width = petalsChipWidth(long, scale)
            assertEquals(150f * scale, width, 0.01f)
            val rect = petalsChipRect(long, 340f, 262f, 96f, scale)
            assertTrue(rect.left >= PETALS_CHIP_MARGIN, "the long chip leaves the left edge")
            assertTrue(rect.right <= PETALS_BLOCK_WIDTH - PETALS_CHIP_MARGIN, "the long chip leaves the right edge")
        }
    }

    @Test
    fun theGiantNameShrinksForLongNamesAndForLargerText() {
        assertEquals(78f, petalsNameSp("Vela", 1f))
        assertEquals(58f, petalsNameSp("Lowfield Q", 1f), 0.01f)
        assertTrue(petalsNameSp("A very long invented artist name that will not fit", 1f) >= PETALS_NAME_MIN_SP)
        assertTrue(petalsNameSp("Lowfield Q", 1.3f) < petalsNameSp("Lowfield Q", 1f))
    }

    @Test
    fun everyCoverIsAButtonAtLeast48dpAcross() {
        val covers = petalsCovers(stop)
        for (width in listOf(392f, 320f)) {
            val metrics = homeAMetrics(width)
            val smallest = covers.minOf { metrics.dp(it.size).value }
            assertTrue(smallest >= 48f, "a cover is $smallest dp at $width")
        }
    }

    @Test
    fun everyShapeStaysInsideItsBox() {
        for (shape in PetalsShape.entries) {
            val points = lobedCoverPoints(shape.lobes, shape.depth)
            assertEquals(MIX_SHAPE_STEPS, points.size)
            points.forEach { (x, y) ->
                assertTrue(x in 0f..1f && y in 0f..1f, "$shape point $x,$y outside the box")
                assertTrue(hypot(x - 0.5f, y - 0.5f) <= 0.5f + 0.001f, "$shape point $x,$y outside the circle")
            }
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
        // The web part: y 1702.8, 612 tall. On an 800 unit screen it is fully there when it starts.
        assertEquals(1f, webAVisibleFraction(top = 1702.8f, height = 612f, scroll = 1702.8f, viewport = 800f))
        // Only its first 35 per cent on screen is exactly the nudge's threshold.
        assertEquals(
            0.35f,
            webAVisibleFraction(top = 1702.8f, height = 612f, scroll = 1702.8f + 612f * 0.65f, viewport = 800f),
            0.001f,
        )
        assertEquals(0f, webAVisibleFraction(top = 1702.8f, height = 612f, scroll = 2400f, viewport = 800f))
    }

    @Test
    fun aWebThatMovedDownIsNotVisibleAtTheOldPlace() {
        // The failure M1 describes: a stale top of 500 says enough of the web is on screen at scroll 0, the real top does not.
        assertTrue(
            webAVisibleFraction(top = 500f, height = 612f, scroll = 0f, viewport = 800f) >=
                WEB_A_NUDGE_VIEWPORT_FRACTION,
        )
        assertEquals(0f, webAVisibleFraction(top = 1702.8f, height = 612f, scroll = 0f, viewport = 800f))
    }
}
