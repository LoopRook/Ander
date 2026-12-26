// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.ui.metroloop.home.a.HomeAPart
import com.metrolist.shared.ui.metroloop.home.a.HomeASection
import com.metrolist.shared.ui.metroloop.home.b.HomeBPart
import com.metrolist.shared.ui.metroloop.home.b.HomeBSection
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecapRulesTest {
    private fun song(
        id: String,
        plays: Int = 1,
    ) = HistoryStatGroup(
        songId = id,
        title = "Song $id",
        artists = "Artist",
        artistNamesJson = null,
        album = null,
        albumId = null,
        thumbnailUrl = null,
        hasSnapshot = false,
        playCount = plays,
        playTimeMs = 0,
        lastPlayedAt = 0,
        lastEventId = 0,
        duration = null,
    )

    @Test
    fun theYearRunsFromJanuaryFirstToToday() {
        val range = recapRange(LocalDate(2026, 12, 22))
        assertEquals(LocalDate(2026, 1, 1), range.start)
        assertEquals(LocalDate(2026, 12, 22), range.end)
        assertEquals(LocalDate(2026, 1, 1), recapRange(LocalDate(2026, 1, 2)).start)
    }

    @Test
    fun onNewYearsDayItIsStillTheYearThatEnded() {
        val range = recapRange(LocalDate(2027, 1, 1))
        assertEquals(LocalDate(2026, 1, 1), range.start)
        assertEquals(LocalDate(2026, 12, 31), range.end)
    }

    @Test
    fun itIsTheYearSoFarOnlyBeforeDecember() {
        for (day in listOf(LocalDate(2026, 1, 2), LocalDate(2026, 11, 30), LocalDate(2027, 1, 2))) {
            assertFalse(recapRange(day).tellsWholeYear(), "$day")
        }
        assertEquals(2027, recapRange(LocalDate(2027, 1, 2)).end.year)
        for (day in listOf(LocalDate(2026, 12, 1), LocalDate(2026, 12, 31), LocalDate(2027, 1, 1))) {
            assertTrue(recapRange(day).tellsWholeYear(), "$day")
        }
    }

    @Test
    fun theCardShowsInDecemberUntilItIsSwipedAwayThatYear() {
        assertFalse(recapCardDue(LocalDate(2026, 11, 30), dismissedYear = 0))
        assertTrue(recapCardDue(LocalDate(2026, 12, 1), dismissedYear = 0))
        assertTrue(recapCardDue(LocalDate(2026, 12, 31), dismissedYear = 2025))
        assertFalse(recapCardDue(LocalDate(2026, 12, 22), dismissedYear = 2026))
        assertFalse(recapCardDue(LocalDate(2027, 1, 1), dismissedYear = 0))
    }

    @Test
    fun thePlaylistTakesTheFirstFiftySongsInTheirOrder() {
        val songs = recapPlaylistSongs((1..80).map { song("s$it") })
        assertEquals((1..50).map { "s$it" }, songs)
    }

    @Test
    fun thePlaylistSkipsWhatCannotBePlayedAndDoublesAndFillsUpFromBelow() {
        val ranked = listOf(song("a"), song("lastfm:x"), song("a"), song("none", plays = 0), song("b"), song("c"))
        assertEquals(listOf("a", "b"), recapPlaylistSongs(ranked, limit = 2))
        assertEquals(listOf("a", "b", "c"), recapPlaylistSongs(ranked))
        assertEquals(emptyList(), recapPlaylistSongs(listOf(song("lastfm:x"))))
    }

    @Test
    fun thePlaylistHasEverySongTheStoryPlays() {
        val ranked = (1..80).map { song("s$it") }
        val songs = recapPlaylistSongs(ranked, played = listOf("s70", "s2", "other", "s61"))
        assertEquals((1..50).map { "s$it" } + listOf("s61", "s70", "other"), songs)
    }

    /** The blend is two seconds (the owner's ears, 2026-12-25), and about half of it is heard before the page turns. */
    @Test
    fun theNextSongIsAskedForALittleBeforeThePageTurns() {
        assertEquals(2_000L, BLEND_MS)
        assertEquals(1_300L, RECAP_EARLY_MS)

        fun dueWith(
            leftMs: Float,
            pageMs: Int,
            reading: Boolean = false,
        ) = recapSongIsDue(1f - leftMs / pageMs / (if (reading) 4 else 1), reading, pageMs)
        for (pageMs in listOf(8_000, 12_000, 14_000)) {
            for (reading in listOf(false, true)) {
                assertEquals(false, dueWith(1_320f, pageMs, reading), "$pageMs $reading")
                assertEquals(true, dueWith(1_280f, pageMs, reading), "$pageMs $reading")
            }
        }
        // Read slowly, the same place on the page is still far from its end.
        assertEquals(false, recapSongIsDue(1f - 1_280f / 12_000, reading = true, pageMs = 12_000))
    }

    @Test
    fun aPageGoesOnWhereItWasHeld() {
        assertEquals(12_000, recapTimeLeft(0f, reading = false, pageMs = 12_000))
        assertEquals(3_000, recapTimeLeft(0.75f, reading = false, pageMs = 12_000))
        assertEquals(0, recapTimeLeft(1f, reading = false, pageMs = 12_000))
        assertEquals(48_000, recapTimeLeft(0f, reading = true, pageMs = 12_000))
        assertEquals(24_000, recapTimeLeft(0.5f, reading = true, pageMs = 12_000))
    }

    /** T148: the owner's times, 156 seconds in all. */
    @Test
    fun aPageStaysAsLongAsItsContentNeeds() {
        val times = RecapChapter.entries.groupBy(::recapPageMs)
        assertEquals(setOf(8_000, 12_000, 14_000), times.keys)
        assertEquals(listOf(RecapChapter.MONTHS, RecapChapter.PERSONALITY), times[14_000])
        assertEquals(
            listOf(
                RecapChapter.TRACKS,
                RecapChapter.ARTISTS,
                RecapChapter.FINDS,
                RecapChapter.ALBUMS,
                RecapChapter.PODCASTS,
                RecapChapter.SUMMARY,
            ),
            times[12_000],
        )
        assertEquals(156_000, RecapChapter.entries.sumOf(::recapPageMs))
    }

    @Test
    fun theScreenStaysOnOnlyWhileTheStoryPlays() {
        fun awake(
            inFront: Boolean = true,
            menuOpen: Boolean = false,
            turnsPages: Boolean = true,
            musicPlays: Boolean = true,
            ended: Boolean = false,
        ) = recapStaysAwake(inFront, menuOpen, turnsPages, musicPlays, ended)
        assertTrue(awake())
        assertTrue(awake(musicPlays = false), "the pages still turn")
        assertTrue(awake(ended = true), "the last song still plays")
        assertTrue(awake(turnsPages = false), "without animations the music still plays")
        assertEquals(false, awake(inFront = false))
        assertEquals(false, awake(menuOpen = true))
        assertEquals(false, awake(ended = true, musicPlays = false), "the last song has ended")
        assertEquals(false, awake(turnsPages = false, musicPlays = false))
    }

    @Test
    fun aTapGoesOnAndTheLeadingEdgeGoesBack() {
        assertEquals(4, recapTapTarget(200f, 392, rightToLeft = false, page = 3, lastPage = 10))
        assertEquals(2, recapTapTarget(40f, 392, rightToLeft = false, page = 3, lastPage = 10))
        assertEquals(4, recapTapTarget(40f, 392, rightToLeft = true, page = 3, lastPage = 10))
        assertEquals(2, recapTapTarget(380f, 392, rightToLeft = true, page = 3, lastPage = 10))
        assertNull(recapTapTarget(40f, 392, rightToLeft = false, page = 0, lastPage = 10))
        assertNull(recapTapTarget(200f, 392, rightToLeft = false, page = 10, lastPage = 10))
    }

    @Test
    fun timeIsToldInHoursThenMinutesThenPlays() {
        assertEquals(RecapAmount(206, RecapUnit.HOURS), recapAmount(206 * 3_600_000L + 3_000_000L, 3412))
        assertEquals(RecapAmount(1, RecapUnit.HOURS), recapAmount(3_600_000L, 20))
        assertEquals(RecapAmount(59, RecapUnit.MINUTES), recapAmount(3_599_000L, 20))
        assertEquals(RecapAmount(12, RecapUnit.PLAYS), recapAmount(0, 12))
    }

    @Test
    fun aRankedRowTellsTimeSoTheOrderCanBeSeen() {
        // As on the phone: four plays above five, because they were heard for longer.
        assertEquals(RecapAmount(14, RecapUnit.MINUTES), recapRankAmount(14 * 60_000L, 4))
        assertEquals(RecapAmount(11, RecapUnit.MINUTES), recapRankAmount(11 * 60_000L, 5))
        assertNull(recapRankAmount(59_999L, 7))
        assertEquals(RecapAmount(3, RecapUnit.PLAYS), recapRankAmount(0, 3))
    }

    @Test
    fun onMuralTheCardStandsUnderYourMixAndMovesTheRestDown() {
        val sections =
            listOf(
                HomeASection(HomeAPart.MIX, 0f, 676f),
                HomeASection(HomeAPart.TODAY, 684f, 512f),
                HomeASection(HomeAPart.NEW, 1236f, 500f),
            )
        val place = placeRecapA(sections)
        assertEquals(736f, place.top)
        assertEquals(948f, place.end)
        assertEquals(sections[0], place.sections[0])
        // The next heading is 26 under the card, and the parts keep their distance to each other.
        assertEquals(974f, place.sections[1].top)
        assertEquals(1526f, place.sections[2].top)
        assertEquals(sections.map { it.height }, place.sections.map { it.height })
    }

    @Test
    fun withoutYourMixTheCardComesFirstUnderTheTopRow() {
        val today = HomeASection(HomeAPart.TODAY, 100f, 512f)
        val mural = placeRecapA(listOf(today))
        assertEquals(100f, mural.top)
        assertTrue(mural.sections.single().top > mural.end)
        val slate = placeRecapB(listOf(HomeBSection(HomeBPart.TODAY, 92f, 500f)))
        assertTrue(slate.top >= 92f)
        assertTrue(slate.sections.single().top >= slate.end)
    }

    @Test
    fun onSlateTheCardStandsUnderYourMixAndMovesTheRestDown() {
        val sections = listOf(HomeBSection(HomeBPart.MIX, -46f, 692f), HomeBSection(HomeBPart.TODAY, 646f, 500f))
        val place = placeRecapB(sections)
        assertEquals(sections[0], place.sections[0])
        assertEquals(684f, place.top)
        assertEquals(920f, place.end)
        assertEquals(place.end, place.sections[1].top)
    }

    @Test
    fun aPageThatEndsWithYourMixIsLongEnoughForTheCard() {
        assertEquals(948f, placeRecapA(listOf(HomeASection(HomeAPart.MIX, 0f, 676f))).end)
        assertEquals(966f, placeRecapB(listOf(HomeBSection(HomeBPart.MIX, 0f, 692f))).end)
    }
}
