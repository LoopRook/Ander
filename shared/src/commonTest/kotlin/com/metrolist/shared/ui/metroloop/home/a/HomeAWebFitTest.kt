/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: the web's card, trail and text fit at large text on three phone widths. Pure numbers; the Compose drawing reads them.
 */

package com.metrolist.shared.ui.metroloop.home.a

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeAWebFitTest {
    private val widths = listOf(360f, 392f, 412f)
    private val fontScales = listOf(1f, 1.3f, 2f)

    private fun scale(width: Float) = width / 392f

    @Test
    fun atNormalTextOnTheDesignPhoneTheTrailIsUnderTheCard() {
        assertEquals(PETALS_CARD_HEIGHT, petalsCardHeight(1f, 1f), 0.5f)
        assertEquals(PETALS_TRAIL_TOP, petalsTrailTop(1f, 1f), 0.5f)
        assertEquals(PETALS_BLOCK_HEIGHT, petalsBlockHeight(1f, 1f), 0.5f)
    }

    /** The owner's phone, 411 dp wide: 689 dp are free between the status bar and the bottom bar with the mini player. */
    @Test
    fun theWholePartFitsOnTheOwnersPhone() {
        val s = scale(411f)
        val shown = petalsTrailTop(1f, s) + petalsTrailHeight(1f, s) - petalsHeadingTop(1f)
        assertTrue(shown * s <= 660f, "the part needs ${shown * s} dp")
    }

    @Test
    fun theCardHoldsTwoTitleLinesTheArtistAndTheStatusAtEveryWidthAndTextSize() {
        for (w in widths) {
            for (fs in fontScales) {
                val s = scale(w)
                val card = petalsCardHeight(fs, s)
                val titleUnits = 2 * 20f * 1.15f * fs
                val statusUnits = 13f * 1.2f * fs
                val artistUnits = 14f * 1.3f * fs
                assertTrue(card >= titleUnits + artistUnits + statusUnits, "the card clips at $w wide, text $fs")
                assertTrue(card * s >= 48f, "the card has no room for a 48 dp target at $w, $fs")
                assertTrue(card >= PETALS_CARD_HEIGHT, "the card is under the mockup's height at $w, $fs")
            }
        }
    }

    @Test
    fun theTrailHoldsItsCaptionAndA48dpRowAtEveryWidthAndTextSize() {
        for (w in widths) {
            for (fs in fontScales) {
                val s = scale(w)
                val trail = petalsTrailHeight(fs, s)
                assertTrue(trail >= 14f * 1.4f * fs + 4f + maxOf(52f, 48f / s), "the trail clips at $w, $fs")
                // The row's items are 48 dp: in design units they are 48 / scale.
                assertTrue(trail * s >= 48f, "the trail is under 48 dp at $w, $fs")
            }
        }
    }

    @Test
    fun theBlockEndsBelowTheTrailAndGrowsWithLargerText() {
        for (w in widths) {
            val s = scale(w)
            var last = 0f
            for (fs in fontScales) {
                val block = petalsBlockHeight(fs, s)
                assertTrue(block >= petalsTrailTop(fs, s) + petalsTrailHeight(fs, s), "the block cuts the trail at $w, $fs")
                assertTrue(block >= last, "a larger text made the block shorter at $w, $fs")
                last = block
            }
        }
    }

    @Test
    fun theTrailStartsEightUnderTheCard() {
        for (w in widths) {
            for (fs in fontScales) {
                val s = scale(w)
                assertEquals(PETALS_CARD_TOP + petalsCardHeight(fs, s) + 8f, petalsTrailTop(fs, s), 0.01f)
            }
        }
    }

    @Test
    fun theLayoutPassesTheWebsHeightToThePage() {
        val tall = petalsBlockHeight(2f, scale(360f))
        val sections =
            homeASections(
                com.metrolist.shared.ui.metroloop.home.picks
                    .HomePicksState(),
                webHeight = tall,
            )
        // With no web nothing is placed; the parameter exists and does not disturb the other parts.
        assertTrue(sections.none { it.part == HomeAPart.WEB })
    }

    @Test
    fun theLineStartsAtTheTopAndWrapsPastTheOutlinesStart() {
        assertEquals(emptyList(), petalsLineParts(100f, 0f))
        assertEquals(listOf(75f to 85f), petalsLineParts(100f, 0.1f))
        assertEquals(listOf(75f to 100f, 0f to 25f), petalsLineParts(100f, 0.5f))
        assertEquals(listOf(75f to 100f, 0f to 75f), petalsLineParts(100f, 1f))
    }

    @Test
    fun aNameIsMadeSmallerBeforeAnyWordIsCut() {
        // A text "fits" at or under 40 sp: the first size that fits is the largest one, not the smallest.
        assertEquals(40f, fitSp(60f, 0.5f) { it <= 40.5f }, 2.5f)
        assertTrue(fitSp(60f, 0.5f) { it <= 40.5f } <= 40.5f)
        // At the base size it stays as it is.
        assertEquals(22f, fitSp(22f) { true })
        // Nothing fits: the smallest allowed size, never smaller.
        assertEquals(30f, fitSp(60f, 0.5f) { false }, 0.001f)
    }

    @Test
    fun theChipsLongestAllowedTextIsItsCapLessPadding() {
        for (fs in fontScales) {
            val cap = petalsChipWidth("x", fs, 10_000f)
            assertTrue(cap <= PETALS_CHIP_CAP + 0.01f)
            assertTrue(cap <= PETALS_CHIP_MAX_WIDTH * fs + 0.01f)
        }
    }
}
