/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T102: the pure layout and tap rules of Slate's "It's been a while" sheet. Invented names only.
 */

package com.metrolist.shared.ui.metroloop.home.b

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeBUsedTest {
    private val widths = listOf(320f, 392f, 600f)
    private val fontScales = listOf(1f, 1.3f, 2f)

    private fun texts(count: Int) =
        listOf(
            "Copper Wire Summer" to "Ada Voss",
            "Extraordinary (Extended Night Mix)" to "Kawa Northlight",
            "Understanding" to "Northbound Choir",
            "Somewhere Beyond the Northern Lighthouse" to "Midnight Cartographers",
        ).take(count).map { HomeBUsedRowText(it.first, it.second) }

    @Test
    fun theSheetIsOneColumnOfBigRowsEndingAtTheBottomMargin() {
        assertEquals(30f, USED_HEADING_TOP)
        assertEquals(24f, USED_HEADING_LEFT)
        assertEquals(78f, USED_SHEET_TOP)
        assertEquals(16f, USED_SHEET_LEFT)
        assertEquals(360f, USED_SHEET_WIDTH)
        assertEquals(77f, USED_ROW_HEIGHT)
        assertEquals(77f, USED_COVER_SIZE)
        assertEquals(283f, USED_COVER_LEFT)
        assertTrue(USED_COVER_LEFT + USED_COVER_SIZE == USED_SHEET_WIDTH)
        assertEquals(0f, homeBUsedHeight(0))
        assertEquals(177f, homeBUsedHeight(1))
        assertEquals(254f, homeBUsedHeight(2))
        assertEquals(331f, homeBUsedHeight(3))
        assertEquals(408f, homeBUsedHeight(4))
        assertEquals(408f, homeBUsedHeight(9))
        for (rows in 1..4) {
            assertEquals(USED_SHEET_TOP + rows * USED_ROW_HEIGHT + USED_BOTTOM_MARGIN, homeBUsedHeight(rows), 0.001f)
        }
    }

    @Test
    fun rowsFillTheSheetAndKeepTheirPartsApart() {
        for (rows in 1..4) {
            for (fontScale in fontScales) {
                val measure = estimatedWebMeasure(fontScale)
                val layouts = homeBUsedRowLayouts(texts(rows), fontScale, measure, measure)
                assertEquals(rows, layouts.size)
                layouts.forEachIndexed { index, row ->
                    assertEquals(index, row.index)
                    assertEquals(WebBox(0f, index * USED_ROW_HEIGHT, USED_SHEET_WIDTH, USED_ROW_HEIGHT), row.row)
                    val parts = mapOf("title" to row.title, "subtitle" to row.subtitle, "cover" to row.cover)
                    for ((label, box) in parts) {
                        assertTrue(box.left >= row.row.left - 0.01f && box.right <= row.row.right + 0.01f, "$label leaves the row")
                        assertTrue(box.top >= row.row.top - 0.01f && box.bottom <= row.row.bottom + 0.01f, "$label leaves the row")
                    }
                    assertFalse(row.title.overlaps(row.cover), "the title touches the cover in row $index")
                    assertFalse(row.subtitle.overlaps(row.cover), "the subtitle touches the cover in row $index")
                    assertFalse(row.title.overlaps(row.subtitle), "the title touches the subtitle in row $index")
                    assertTrue(row.title.bottom <= row.subtitle.top + 0.01f)
                    assertTrue(row.titleSp <= USED_TITLE_MAX_SP + 0.01f)
                    assertTrue(row.subtitleSp <= USED_SUBTITLE_MAX_SP + 0.01f)
                    assertTrue(row.titleLines == 1 && row.subtitleLines in 0..1)
                    if (!row.titleEllipsized) {
                        assertTrue(measure(row.row.let { texts(rows)[index].title }, row.titleSp) <= USED_TITLE_FIT_WIDTH + 0.01f)
                    }
                }
                assertEquals(rows * USED_ROW_HEIGHT, layouts.last().row.bottom)
                layouts.forEach { row ->
                    assertEquals(USED_SHEET_TOP + row.row.top, USED_SHEET_TOP + row.index * USED_ROW_HEIGHT)
                }
            }
        }
    }

    @Test
    fun longTitlesAndLargeTextKeepTitlesAndSubtitlesInsideTheirRows() {
        val long = HomeBUsedRowText("Somewhere Beyond the Northern Lighthouse and Even Further", "Midnight Cartographers and Friends")
        val normal = HomeBUsedRowText("Copper Wire Summer", "Ada Voss")
        for (width in widths) {
            val scale = width / HOME_B_DESIGN_WIDTH
            for (fontScale in fontScales) {
                val measure = estimatedWebMeasure(fontScale)
                val rows = homeBUsedRowLayouts(listOf(normal, long), fontScale, measure, measure)
                assertFalse(rows[0].titleEllipsized || rows[0].subtitleEllipsized)
                assertTrue(rows[1].titleEllipsized, "the very long title should end in an ellipsis at $width and $fontScale")
                assertFalse(rows[1].subtitleEllipsized, "the artist line is not a song title and is never cut")
                for (row in rows) {
                    assertTrue(row.title.bottom <= row.subtitle.top + 0.01f)
                    assertTrue(row.subtitle.bottom <= row.row.bottom - USED_SUBTITLE_BOTTOM_PAD + 0.01f)
                    assertTrue(row.row.height * scale >= 48f - 0.01f)
                    assertTrue(row.cover.width * scale >= 48f - 0.01f)
                }
            }
        }
    }

    @Test
    fun theHeadingGrowsWithTextAndPushesTheSheetAndPartDown() {
        val heading = "It's been a while"
        assertEquals(USED_SHEET_TOP, homeBUsedSheetTop(heading, 1f), 0.001f)
        for (rows in 1..4) {
            for (fontScale in fontScales) {
                val line = homeBUsedHeadingLineHeight(heading, fontScale)
                val sheetTop = homeBUsedSheetTop(heading, fontScale)
                assertTrue(USED_HEADING_TOP + line <= sheetTop + 0.001f, "the heading touches the sheet at $fontScale")
                assertEquals(sheetTop + rows * USED_ROW_HEIGHT + USED_BOTTOM_MARGIN, homeBUsedHeight(rows, sheetTop), 0.001f)
                if (fontScale > 1f) assertTrue(sheetTop > USED_SHEET_TOP)
            }
        }
    }

    @Test
    fun onlyAsManyRowsAsTheSlotHasRoomForAreDrawn() {
        assertEquals(0, homeBUsedRowsInSlot(0f, USED_SHEET_TOP))
        assertEquals(0, homeBUsedRowsInSlot(100f, USED_SHEET_TOP))
        for (rows in 1..4) {
            val height = homeBUsedHeight(rows)
            assertEquals(rows, homeBUsedRowsInSlot(height, USED_SHEET_TOP))
            val top = homeBUsedSheetTop("It's been a while", 2f)
            assertEquals(rows, homeBUsedRowsInSlot(homeBUsedHeight(rows, top), top))
        }
    }
}
