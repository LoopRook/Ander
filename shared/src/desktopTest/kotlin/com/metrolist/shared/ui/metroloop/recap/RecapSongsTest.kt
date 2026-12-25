// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.wrapped.ListeningAgeData
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** T136: the music belongs to the page. Song n is by artist n, on album n, and has its own cover. */
class RecapSongsTest {
    private fun story(snapshot: HistoryStatisticsSnapshot) =
        RecapStory(
            fullRecapYear(snapshot),
            recapRange(LocalDate(2026, 12, 22)),
            ListeningAgeData(31, 2013, 2010),
            recapNightOwl(),
            RecapChapter.entries.toList(),
        )

    private fun plays(story: RecapStory): Map<RecapChapter, SongItem> {
        val songs = recapChapterSongs(story)
        assertEquals(story.chapters.size, songs.size, "every page has its own place in the soundtrack")
        return story.chapters.zip(songs).toMap()
    }

    @Test
    fun aPageAboutASongPlaysTheSongWhoseCoverItShows() {
        for (count in listOf(1, 3, 8)) {
            val story = story(recapYear(count))
            for ((chapter, song) in plays(story)) {
                if (recapSongPlace(chapter) != null) assertEquals(story.cover(chapter), song.thumbnail, "$chapter of $count songs")
            }
        }
        val story = story(recapYear())
        assertEquals(story.cover(RecapChapter.MONTHS), plays(story).getValue(RecapChapter.MONTHS).thumbnail)
    }

    @Test
    fun aPageAboutAnArtistOrAlbumPlaysASongOfTheirs() {
        val songs = plays(story(recapYear()))
        assertEquals("s1", songs.getValue(RecapChapter.ARTISTS).id)
        assertEquals("s2", songs.getValue(RecapChapter.MIX).id)
        assertEquals("s4", songs.getValue(RecapChapter.FINDS).id)
        assertEquals("s1", songs.getValue(RecapChapter.ALBUMS).id)
        assertEquals("s1", songs.getValue(RecapChapter.SUMMARY).id)
    }

    /** [songs] of the year's eight are by its top artist. */
    private fun withTopArtistOf(vararg songs: Int): HistoryStatisticsSnapshot =
        recapYear().let { year ->
            val top = year.songItems.first().artists
            year.copy(songItems = year.songItems.map { if (it.id.drop(1).toInt() in songs) it.copy(artists = top) else it })
        }

    /** The owner's wish: the top artist's page does not play the top song a second time, nor the song of the page before it. */
    @Test
    fun theTopArtistsPagePlaysASongThatWasNotJustHeard() {
        fun played(vararg songs: Int) = plays(story(withTopArtistOf(*songs)))
        assertEquals("s4", played(1).getValue(RecapChapter.STREAK).id)
        assertEquals("s6", played(1, 6, 7).getValue(RecapChapter.ARTISTS).id)
        assertEquals("s7", played(1, 4, 7).getValue(RecapChapter.ARTISTS).id)
        assertEquals("s1", played(1).getValue(RecapChapter.ARTISTS).id, "the only one there is")
        assertEquals("s1", played(1, 6).getValue(RecapChapter.TRACKS).id)
    }

    /** T139: an episode must not start talking. */
    @Test
    fun onThePodcastsPageTheSongBeforeItGoesOn() {
        val story = story(recapYear())
        val songs = plays(story)
        assertEquals("show1", story.cover(RecapChapter.PODCASTS))
        assertEquals(songs.getValue(RecapChapter.ALBUMS), songs.getValue(RecapChapter.PODCASTS))
    }

    /** A song that is only known from Last.fm has a cover but nothing to play. */
    @Test
    fun anotherSongPlaysWhereTheShownOneCannot() {
        val songs = plays(story(recapYear(unplayable = 2)))
        assertEquals(false, songs.values.any { it.id == "s2" })
        assertEquals("s3", songs.getValue(RecapChapter.HOURS).id)
    }

    @Test
    fun aYearWithNothingToPlayHasNoSoundtrack() = assertEquals(emptyList(), recapChapterSongs(story(recapYear(1, unplayable = 1))))
}
