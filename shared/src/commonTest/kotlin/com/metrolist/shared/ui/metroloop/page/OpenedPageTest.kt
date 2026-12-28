/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the pure rules of the opened pages: the days of History, where Slate's sheets end, and the busiest weekday.
 */

package com.metrolist.shared.ui.metroloop.page

import com.metrolist.shared.model.HistoryDateBucket
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OpenedPageTest {
    private val zone = TimeZone.UTC

    private fun at(
        month: Int,
        day: Int,
        hour: Int = 12,
    ) = LocalDateTime(2026, month, day, hour, 0).toInstant(zone).toEpochMilliseconds()

    // A Wednesday.
    private val now = at(12, 16, 20)

    @Test
    fun historyIsSplitIntoDaysAndMonths() {
        val marks =
            listOf(
                HistoryMark("Ada, Bo", at(12, 16, 19), "a1"),
                HistoryMark("Cy", at(12, 16, 18), "c1"),
                HistoryMark("Ada", at(12, 16, 17), "a2"),
                HistoryMark("Bo", at(12, 15)),
                HistoryMark("Cy", at(10, 20)),
                HistoryMark("Cy", at(9, 20)),
            )
        val days = historyDays(marks, now, zone)
        assertEquals(
            listOf(HistoryDateBucket.TODAY, HistoryDateBucket.YESTERDAY, HistoryDateBucket.MONTH, HistoryDateBucket.MONTH),
            days.map { it.bucket },
        )
        assertEquals(listOf("2026-10", "2026-9"), days.takeLast(2).map { it.key })
        assertEquals(listOf(0, 3, 4, 5), days.map { it.start })
        assertEquals(3, days.first().count)
        assertEquals("Ada", days.first().mostly)
        assertEquals("a1", days.first().cover)
    }

    @Test
    fun nobodyIsNamedWhenNobodyLeads() {
        val tie = listOf("Ada", "Ada", "Bo", "Bo").map { HistoryMark(it, at(12, 16, 10)) }
        assertNull(historyDays(tie, now, zone).single().mostly)
        assertNull(historyDays(listOf(HistoryMark("Ada", at(12, 16, 10))), now, zone).single().mostly)
    }

    @Test
    fun neighborsOfOneGroupShareASheet() {
        val pieces =
            listOf(
                SheetPiece(null, 0f, 100f),
                SheetPiece("a", 100f, 160f),
                SheetPiece("a", 160f, 220f),
                SheetPiece(null, 220f, 260f),
                SheetPiece("b", 260f, 300f),
            )
        assertEquals(listOf(100f to 220f, 260f to 300f), pageSheetSpans(pieces, height = 1000f, overshoot = 60f))
    }

    @Test
    fun aSheetCutOffByTheScreenRunsPastIt() {
        val pieces = listOf(SheetPiece("a", -20f, 500f), SheetPiece("a", 500f, 1010f))
        assertEquals(listOf(-60f to 1060f), pageSheetSpans(pieces, height = 1000f, overshoot = 60f))
    }

    @Test
    fun theBusiestWeekdayCountsEveryWeek() {
        // Two Fridays of 6 beat one Monday of 10.
        val daily = mapOf("2026-12-04" to 6, "2026-12-11" to 6, "2026-12-07" to 10, "2026-12-08" to 0, "not a day" to 99)
        assertEquals(DayOfWeek.FRIDAY, busiestWeekday(daily)?.dayOfWeek)
        assertNull(busiestWeekday(emptyMap()))
    }
}
