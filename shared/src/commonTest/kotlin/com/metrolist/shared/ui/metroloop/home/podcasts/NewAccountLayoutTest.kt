/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: the new account page's measurements in both styles, at the three phone widths the layout broke on before (320, 360,
 * 392 dp) and at text size 1.0 and 2.0: every text scales with the layout, no tap target is under 48 dp, every box is at
 * least as tall as the text in it, and a part with nothing to show takes no room.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NewAccountLayoutTest {
    private val widths = listOf(320f, 360f, 392f)
    private val fontScales = listOf(1f, 2f)
    private val styles = NewAccountStyle.entries

    private inline fun everywhere(check: (NewAccountStyle, ShowsMetrics, NewAccountLayout) -> Unit) {
        for (style in styles) {
            for (width in widths) {
                for (font in fontScales) {
                    val m = ShowsMetrics(width / 392f, font)
                    check(style, m, newAccountLayout(m, style, picks = 6))
                }
            }
        }
    }

    @Test
    fun noTapTargetIsUnder48dp() {
        everywhere { style, m, layout ->
            val min = 48f / m.scale
            assertTrue(layout.searchHeight >= min - 0.01f, "$style search ${layout.searchHeight} < $min")
            assertTrue(layout.followHeight >= min - 0.01f, "$style follow ${layout.followHeight} < $min")
        }
    }

    @Test
    fun noTextIsUnder12Point5SpAndAllOfItScalesWithTheLayout() {
        everywhere { style, m, layout ->
            for ((name, sp) in layout.texts) {
                assertTrue(sp >= 12.5f - 0.001f, "$style $name ${sp}sp at ${m.scale}")
            }
        }
        // The same text is smaller on a narrow phone than on a wide one, until the 12.5 floor.
        for (style in styles) {
            val wide = newAccountLayout(ShowsMetrics(1f), style, 6).texts.getValue("heading")
            val narrow = newAccountLayout(ShowsMetrics(320f / 392f), style, 6).texts.getValue("heading")
            assertTrue(narrow < wide, "$style heading did not shrink on a narrow phone")
        }
    }

    @Test
    fun theHeadingKeepsTwoLinesAndItsTextSizeIsCappedAtLargeSizes() {
        everywhere { style, m, layout ->
            assertEquals(2, layout.headingLines)
            assertTrue(layout.headingFontScale <= 1.3f + 0.001f)
            assertTrue(layout.headingFontScale <= m.fontScale + 0.001f)
            val line = ShowsMetrics(m.scale, layout.headingFontScale).lineUnits(layout.headingDesignSp, NEW_ACCOUNT_HEADING_LINE)
            assertTrue(layout.headingHeight >= 2 * line - 0.01f, "$style heading box ${layout.headingHeight} < two lines of $line")
        }
    }

    @Test
    fun aCardIsAsTallAsItsCoverTwoTitleLinesTheAuthorLineAndTheFollowButton() {
        everywhere { style, m, layout ->
            val title = m.lineUnits(layout.titleDesignSp, TITLE_LINE)
            val author = m.lineUnits(layout.authorDesignSp, AUTHOR_LINE)
            val needed = layout.coverSize + 2 * title + author + layout.followHeight
            assertTrue(layout.cardHeight >= needed - 0.01f, "$style card ${layout.cardHeight} < $needed")
        }
    }

    @Test
    fun largerTextMakesBoxesTallerNotTextOverflow() {
        for (style in styles) {
            for (width in widths) {
                val normal = newAccountLayout(ShowsMetrics(width / 392f, 1f), style, 6)
                val large = newAccountLayout(ShowsMetrics(width / 392f, 2f), style, 6)
                assertTrue(large.cardHeight > normal.cardHeight, "$style $width card")
                assertTrue(large.height > normal.height, "$style $width page")
            }
        }
    }

    @Test
    fun picksStayInsideThePhoneWidth() {
        for (width in widths) {
            val slate = newAccountLayout(ShowsMetrics(width / 392f), NewAccountStyle.SLATE, 6)
            assertEquals(2, slate.columns)
            assertEquals(3, slate.rows)
            assertTrue(slate.side * 2 + slate.columns * slate.cardWidth + slate.cardGap <= 392f + 0.01f)
            val mural = newAccountLayout(ShowsMetrics(width / 392f), NewAccountStyle.MURAL, 6)
            assertEquals(1, mural.rows)
            assertEquals(6, mural.columns)
        }
    }

    @Test
    fun withoutPicksTheLabelAndTheCardsTakeNoRoom() {
        for (style in styles) {
            val m = ShowsMetrics(1f)
            val none = newAccountLayout(m, style, picks = 0)
            val some = newAccountLayout(m, style, picks = 2)
            assertNull(none.labelTop)
            assertNull(none.picksTop)
            assertEquals(0, none.rows)
            assertTrue(none.height < some.height)
            // The page ends right under the search box (and its panel in Slate), with only the end margin below.
            assertTrue(none.height <= maxOf(none.searchTop + none.searchHeight, none.panelHeight) + 24f)
        }
    }

    @Test
    fun partsAreStackedWithoutOverlap() {
        everywhere { style, _, layout ->
            assertTrue(layout.searchTop >= layout.headingTop + layout.headingHeight - 0.01f, "$style search over heading")
            val label = layout.labelTop ?: error("labelTop")
            val picks = layout.picksTop ?: error("picksTop")
            assertTrue(label >= layout.searchTop + layout.searchHeight - 0.01f, "$style label over search")
            assertTrue(picks >= label + layout.labelHeight - 0.01f, "$style picks over label")
            val rows = layout.rows
            val end = picks + rows * layout.cardHeight + (rows - 1) * layout.cardGap
            assertTrue(layout.height >= end - 0.01f, "$style page ${layout.height} ends before its cards at $end")
        }
    }
}
