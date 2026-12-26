// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.ui.wrapped.ReleaseYears
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

/** T148: the story's numbers stand still while it is open. */
class RecapVisitTest {
    private val visit = RecapVisit(recapRange(LocalDate(2026, 12, 22)))
    private val years = ReleaseYears(songs = (1..8).associate { "s$it" to 2000 + it })
    private val none = ReleaseYears()
    private val last get() = visit.story!!.chapters.lastIndex

    @Test
    fun theYearsThatThePhoneKnowsAreThereFromTheStart() {
        visit.freeze(fullRecapYear(), years)
        assertEquals(39, visit.story?.age?.age)
        assertEquals(true, RecapChapter.LISTENING_AGE in visit.story!!.chapters)
    }

    @Test
    fun whatIsReadLaterWaitsForTheNextOpening() {
        visit.freeze(fullRecapYear(), years)
        val story = visit.story
        visit.freeze(fullRecapYear(recapYear(3)), years)
        assertSame(story, visit.story)
        visit.late(ReleaseYears(songs = (1..8).associate { "s$it" to 1970 }), page = 0)
        assertSame(story, visit.story, "a page that is there does not change")
    }

    @Test
    fun aLatePageComesAtTheEndOfTheStoryOnly() {
        visit.freeze(fullRecapYear(), none)
        val before = visit.story!!.chapters
        // Two pages before the end: the age comes right after it, before the personality.
        visit.late(years, page = last - 2)
        val after = visit.story!!.chapters
        assertEquals(before.dropLast(2), after.take(before.size - 2), "nothing before it moves")
        assertEquals(listOf(RecapChapter.LISTENING_AGE, RecapChapter.PERSONALITY, RecapChapter.SUMMARY), after.drop(before.size - 2))
        assertNotNull(visit.story?.age)
    }

    @Test
    fun aLatePageDoesNotComeBeforeThePageThatShows() {
        visit.freeze(fullRecapYear(), none)
        val story = visit.story
        visit.late(years, page = last - 1)
        assertSame(story, visit.story)
    }
}
