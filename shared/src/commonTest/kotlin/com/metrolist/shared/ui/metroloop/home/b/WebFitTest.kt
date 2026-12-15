/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T89: the fit rules for Slate's web text and the trail caption. Invented names only.
 */

package com.metrolist.shared.ui.metroloop.home.b

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebFitTest {
    private val widths = listOf(360f, 392f, 412f)
    private val fontScales = listOf(1f, 1.3f, 2f)

    @Test
    fun trailCaptionNeverReachesTheTilesAtAnyWidthAndTextSize() {
        for (width in widths) {
            val scale = width / HOME_B_DESIGN_WIDTH
            for (fontScale in fontScales) {
                val captionBottom = WEB_TRAIL_CAPTION_SP * 1.4f * fontScale
                assertTrue(webTrailRowTop(fontScale) >= captionBottom, "the caption reaches the tiles at $width and $fontScale")
                assertTrue(
                    webTrailNeededHeight(fontScale, scale) <= WEB_TRAIL_HEIGHT + 0.001f,
                    "the trail needs ${webTrailNeededHeight(fontScale, scale)} of $WEB_TRAIL_HEIGHT at $width and $fontScale",
                )
            }
        }
        assertEquals(WEB_TRAIL_ROW_TOP, webTrailRowTop(1f), 0.001f)
    }

    @Test
    fun aNameIsMadeSmallerSoItsLongestWordFitsAndNeverBelowTheFloor() {
        val name = "Wolfeschlegelsteinhausen Band"
        for (fontScale in fontScales) {
            val sp = webWordFitSp(name, 76f, 21f, 12f, fontScale)
            assertTrue(sp in 12f..21f)
            val longest = "Wolfeschlegelsteinhausen".length * WORD_LETTER_SHARE * fontScale * sp
            assertTrue(sp == 12f || longest <= 76f + 0.01f, "the word does not fit at $fontScale")
        }
        assertEquals(21f, webWordFitSp("Velvet Static", 88f, 21f, 12f, 1f), 0.001f)
        assertEquals(21f, webWordFitSp("", 88f, 21f, 12f, 1f), 0.001f)
    }

    @Test
    fun wordFitShareKeepsTheFullSizeWhenTheWordFits() {
        assertEquals(1f, wordFitShare("Two words", 100f, 0.6f) { it.length * 5f }, 0.001f)
        assertEquals(0.5f, wordFitShare("Longword", 20f, 0.3f) { it.length * 5f }, 0.001f)
        assertEquals(0.6f, wordFitShare("Longword", 5f, 0.6f) { it.length * 5f }, 0.001f)
    }

    @Test
    fun theHeadingShrinksToOneLineAtLargeText() {
        for (width in widths) {
            for (fontScale in fontScales) {
                val sp = webHeadingSp("Try something new", 344f, 24f, fontScale)
                assertTrue(sp in 14f..24f)
                if (sp > 14f) {
                    assertTrue("Try something new".length * WORD_LETTER_SHARE * fontScale * sp <= 344.01f, "the heading does not fit")
                }
            }
        }
        assertEquals(24f, webHeadingSp("Try something new", 344f, 24f, 1f), 0.001f)
    }
}
