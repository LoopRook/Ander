// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.ui.wrapped.ListeningAgeData
import kotlin.test.Test
import kotlin.test.assertEquals

/** T139: the approved order, and which pages a thin year leaves out. */
class RecapChaptersTest {
    private val age = ListeningAgeData(31, 2013, 2010)

    private fun without(vararg missing: RecapChapter) = RecapChapter.entries - missing.toSet()

    private fun full(
        months: Int = 3,
        finds: Int? = 3,
        podcasts: RecapPodcasts? = recapPodcastYear(),
        timeMs: Long = 100 * HOUR,
    ): List<RecapChapter> {
        val all = fullRecapYear(recapYear(timeMs = timeMs))
        val data = RecapData(all.snapshot, all.months.take(months), finds?.let { all.finds?.take(it) }, podcasts)
        return recapChapters(data, age, recapNightOwl())
    }

    @Test
    fun theFifteenPagesInTheApprovedOrder() {
        assertEquals(
            "COVER TIME HOURS TRACKS MONTHS STREAK ARTISTS MIX FINDS DAY ALBUMS PODCASTS LISTENING_AGE PERSONALITY SUMMARY",
            full().joinToString(" "),
        )
    }

    @Test
    fun thinDataLeavesAPageOut() {
        assertEquals(without(RecapChapter.MONTHS), full(months = 2))
        assertEquals(without(RecapChapter.FINDS), full(finds = 2))
        assertEquals(without(RecapChapter.FINDS), full(finds = null))
        assertEquals(without(RecapChapter.PODCASTS), full(podcasts = null))
        assertEquals(without(RecapChapter.PODCASTS), full(podcasts = recapPodcastYear(1, HOUR - 1)))
        assertEquals(RecapChapter.entries.toList(), full(podcasts = recapPodcastYear(1, HOUR)))
        assertEquals(without(RecapChapter.TIME), full(timeMs = 59_999))
        assertEquals(RecapChapter.entries.toList(), full(timeMs = 60_000))
        assertEquals(
            without(RecapChapter.LISTENING_AGE, RecapChapter.PERSONALITY),
            recapChapters(fullRecapYear(), null, null),
        )
    }
}
