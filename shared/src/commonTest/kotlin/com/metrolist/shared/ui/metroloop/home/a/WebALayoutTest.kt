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

    /** Every name long enough to reach the chip cap, so the pairs are tested at their widest. */
    private val longStop =
        WebStop(
            artist("lead", "Lowfield Choir"),
            listOf(
                artist("a", "Florence and the Machine Tribute"),
                artist("b", "Mumford and Sons Band"),
                artist("c", "The Extremely Long Artist Name"),
                artist("d", "Second Window Ensemble"),
                artist("e", "Amber Hours Orchestra"),
            ),
        )

    private fun overlaps(
        a: PetalsRect,
        b: PetalsRect,
    ): Boolean = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    @Test
    fun theCoversTakeThePetalsPlacesAndSizes() {
        val covers = petalsCovers(stop)
        // the share itself is pinned, so the sizes below cannot drift with it
        assertEquals(0.88f, PETALS_SHARE)
        assertEquals(listOf("lead", "a", "b", "c", "d", "e"), covers.map { it.artistId })
        assertEquals(listOf(196f, 64f, 330f, 340f, 62f, 250f), covers.map { it.x })
        assertEquals(listOf(205f, 62f, 62f, 262f, 300f, 346f).map { it * PETALS_SHARE }, covers.map { it.y })
        assertEquals(listOf(236f, 108f, 116f, 96f, 104f, 112f).map { it * PETALS_SHARE }, covers.map { it.size })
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
    fun everyChipSitsInsideTheStageAndTheBlock() {
        for (scale in listOf(1f, 1.3f)) {
            for (chip in petalsChips(stop, scale)) {
                val rect = chip.rect
                val top = PETALS_STAGE_TOP + rect.top
                assertTrue(rect.left >= 0f, "${chip.name} leaves the left edge")
                assertTrue(rect.right <= PETALS_BLOCK_WIDTH, "${chip.name} leaves the right edge")
                assertTrue(top >= PETALS_STAGE_TOP, "${chip.name} starts above the stage")
                assertTrue(
                    top + rect.height <= PETALS_STAGE_TOP + PETALS_STAGE_HEIGHT,
                    "${chip.name} runs past the stage",
                )
                assertTrue(top + rect.height <= HOME_A_WEB_HEIGHT, "${chip.name} runs past the part")
            }
        }
    }

    @Test
    fun noTwoChipsOverlapAtNormalOrLargeText() {
        for (scale in listOf(1f, 1.3f)) {
            val chips = petalsChips(longStop, scale)
            assertEquals(5, chips.size)
            for (i in chips.indices) {
                for (j in i + 1 until chips.size) {
                    assertFalse(
                        overlaps(chips[i].rect, chips[j].rect),
                        "${chips[i].name} overlaps ${chips[j].name} at $scale",
                    )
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
            assertTrue(width <= PETALS_CHIP_CAP, "the chip is wider than the pair cap at $scale")
        }
        // A name longer than the cap allows is ellipsized, not pushed off the block.
        val long = "The Longfield Community Choir of Somewhere Else"
        for (scale in listOf(1f, 1.3f)) {
            val width = petalsChipWidth(long, scale)
            assertEquals(minOf(150f * scale, PETALS_CHIP_CAP), width, 0.01f)
            val rect = petalsChipRect(long, 340f, 262f, 96f, scale)
            assertTrue(rect.left >= PETALS_CHIP_MARGIN, "the long chip leaves the left edge")
            assertTrue(rect.right <= PETALS_BLOCK_WIDTH - PETALS_CHIP_MARGIN, "the long chip leaves the right edge")
        }
    }

    @Test
    fun theGiantNameKeepsItsPlaceUnderTheHeadingAtEveryWidth() {
        assertEquals(PETALS_HEADING_TOP, petalsHeadingTop(1f), 0.01f)
        assertEquals(54f, petalsNameDesignSp("Vela"))
        assertEquals(29f, petalsNameDesignSp("Lowfield Q Lowfield "), 0.01f)
        for (width in listOf(392f, 320f)) {
            val metrics = homeAMetrics(width)
            for (text in listOf(1f, 1.3f)) {
                val nameSp = petalsNameSp("Vela", text, metrics.scale)
                val nameTop = metrics.dp(PETALS_NAME_TOP).value
                val nameLine = nameSp * 0.95f * text
                val nameBottom = metrics.dp(PETALS_NAME_BOTTOM).value
                assertTrue(nameTop + nameLine <= nameBottom + 0.01f, "the name leaves its place at $width / $text")
                val headingTop = metrics.dp(petalsHeadingTop(text)).value
                val headingLine = PETALS_HEADING_LINE * metrics.scale * text
                assertTrue(headingTop + headingLine <= nameTop + 0.01f, "the heading reaches the name at $width / $text")
            }
        }
    }

    @Test
    fun chipTextScalesWithThePhoneWidth() {
        assertEquals(14f, petalsChipSp(1f), 0.001f)
        assertEquals(14f * 320f / 392f, petalsChipSp(homeAMetrics(320f).scale), 0.001f)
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
    fun everyShapeIsUsedAndAnArtistKeepsTheirs() {
        val ids = List(500) { "artist$it" }
        assertEquals(PetalsShape.entries.toSet(), ids.map(::petalsShapeFor).toSet())
        assertEquals(ids.map(::petalsShapeFor), ids.map(::petalsShapeFor))
    }

    @Test
    fun everyShapeStaysInsideItsBox() {
        for (shape in PetalsShape.entries) {
            val points = lobedCoverPoints(shape.lobes, shape.depth)
            assertEquals(mixShapeSteps(shape.lobes), points.size)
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
