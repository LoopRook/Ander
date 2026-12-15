/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T102: the fit rules for Slate's web text and trail caption. Invented names only.
 */

package com.metrolist.shared.ui.metroloop.home.b

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WebFitTest {
    private val widths = listOf(320f, 392f, 600f)
    private val fontScales = listOf(1f, 1.3f, 2f)

    @Test
    fun trailCaptionNeverReachesTheTilesAtAnyWidthAndTextSize() {
        for (width in widths) {
            val scale = width / HOME_B_DESIGN_WIDTH
            for (fontScale in fontScales) {
                val share = webTrailCaptionShare(fontScale, scale)
                val captionHeight = WEB_TRAIL_CAPTION_SP * share * 1.4f * fontScale
                assertTrue(webTrailRowTop(fontScale, scale) >= captionHeight + 4f - 0.001f, "the caption reaches the tiles at $width")
                assertTrue(
                    webTrailNeededHeight(fontScale, scale) <= WEB_TRAIL_HEIGHT + 0.001f,
                    "the trail needs ${webTrailNeededHeight(fontScale, scale)} of $WEB_TRAIL_HEIGHT at $width and $fontScale",
                )
                assertTrue(share in 0.25f..1f)
            }
        }
        assertEquals(WEB_TRAIL_ROW_TOP, webTrailRowTop(1f, 1f), 0.001f)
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

    @Test
    fun aNameShrinksInsteadOfBeingCutAtAnyTextSize() {
        val names = listOf("Paper Harbour", "North Window", "A Very Long Artist Name That Keeps Going", "Wolfeschlegelsteinhausen")
        for (fontScale in fontScales) {
            val measure = estimatedWebMeasure(fontScale)
            for (name in names) {
                val fit = fitWebText(name, 328f, 49f, 42f, 6f, 1, 1.04f, fontScale, measure)
                assertFalse(fit.ellipsized)
                assertEquals(1, fit.lines)
                assertTrue(measure(name, fit.sp) <= 328f + 0.01f, "$name does not fit at $fontScale")
                assertTrue(fit.sp * 1.04f * fontScale <= 49f + 0.01f)
            }
        }
    }

    @Test
    fun aSongTitleDropsWholeWordsWithAnEllipsisOnlyWhenItCannotFit() {
        val measure = estimatedWebMeasure(1f)
        val short = fitWebText("Slow Lanterns", 160f, 98f, 20f, 12f, 3, 1.1f, 1f, measure, allowEllipsis = true)
        assertFalse(short.ellipsized)
        val long = fitWebText("Everything We Left on the Last Train", 160f, 44f, 20f, 12f, 1, 1.1f, 1f, measure, allowEllipsis = true)
        assertTrue(long.ellipsized)
        assertTrue(long.sp * 1.1f <= 44f + 0.01f)
        val words = "Everything We Left on the Last Train".split(' ')
        val shown = fitWholeWords("Everything We Left on the Last Train", 160f, 1) { it.length * 0.58f * 20f }
        assertTrue(shown.text.endsWith("\u2026"))
        val kept = shown.text.removeSuffix("\u2026").split(' ')
        assertEquals(words.take(kept.size), kept)
    }

    @Test
    fun theFullSongLabelAlwaysFitsItsButton() {
        val labels = listOf("Full song", "Whole song")
        val widths = listOf(320f, 392f, 600f)
        for (width in widths) {
            val scale = width / HOME_B_DESIGN_WIDTH
            for (fontScale in fontScales) {
                val measure = estimatedWebMeasure(fontScale)
                val minTouch = WEB_MIN_TARGET_DP / scale
                val buttonHeight = maxOf(WEB_FULL_HEIGHT, minTouch)
                val inner = WEB_FULL_WIDTH - WEB_BUTTON_PAD * 2f
                for (label in labels) {
                    val fit = fitWebButtonLabel(label, inner, buttonHeight, fontScale, measure)
                    assertFalse(fit.ellipsized, "$label is cut at $width and $fontScale")
                    assertTrue(fit.lines in 1..2)
                    assertTrue(fit.lines * fit.sp * WEB_BUTTON_LINE * fontScale <= buttonHeight + 0.01f)
                    val box = WebBox(0f, 0f, inner, buttonHeight)
                    assertTrue(box.width > 0f)
                }
            }
        }
    }
}
