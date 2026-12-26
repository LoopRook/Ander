// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryArtistCredit
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.model.ArtistTiny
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

    /** Song [song]'s artists are the artists with these [numbers], in this order. */
    private fun HistoryStatisticsSnapshot.credit(
        song: Int,
        vararg numbers: Int,
    ): HistoryStatisticsSnapshot =
        copy(
            songItems =
                songItems.map { item ->
                    if (item.id == "s$song") item.copy(artists = numbers.map { ArtistTiny("a$it", "Artist $it") }) else item
                },
        )

    /** T145: a song that only features the artist sounds like somebody else's. */
    @Test
    fun anArtistsPagePlaysTheirOwnSongAndNotOneTheyAreAGuestOn() {
        val year =
            recapYear()
                .credit(3, 3, 1, 2, 4)
                .credit(6, 1)
                .credit(7, 2)
                .credit(2, 5)
                .credit(4, 5)
                .credit(8, 4)
        val songs = plays(story(year))
        assertEquals("s6", songs.getValue(RecapChapter.ARTISTS).id)
        assertEquals("s7", songs.getValue(RecapChapter.MIX).id)
        assertEquals("s8", songs.getValue(RecapChapter.FINDS).id)
    }

    @Test
    fun aGuestSongPlaysWhenTheArtistHasNoOther() {
        val songs = plays(story(recapYear().credit(1, 5).credit(6, 6, 1)))
        assertEquals("s6", songs.getValue(RecapChapter.ARTISTS).id)
    }

    /** T145: the page before (the streak's) plays song 4, the only one by the top artist: it goes on. */
    @Test
    fun theOnlySongByTheTopArtistGoesOnFromThePageBefore() {
        val songs = plays(story(recapYear().credit(1, 5).credit(4, 1)))
        assertEquals("s4", songs.getValue(RecapChapter.STREAK).id)
        assertEquals("s4", songs.getValue(RecapChapter.ARTISTS).id)
    }

    /** T145: a song that YouTube took down is still in the history, but it cannot be fetched. */
    @Test
    fun anArtistsPagePassesOverASongThatIsGone() {
        val year = recapYear().credit(6, 1).credit(7, 1)
        val gone = year.copy(songItems = year.songItems.map { if (it.id == "s6") it.copy(isUnavailable = true) else it })
        assertEquals("s7", plays(story(gone)).getValue(RecapChapter.ARTISTS).id)
    }

    @Test
    fun anArtistWhoseOnlySongIsGoneKeepsIt() {
        val year = recapYear().credit(1, 5).credit(6, 1)
        val gone = year.copy(songItems = year.songItems.map { if (it.id == "s6") it.copy(isUnavailable = true) else it })
        assertEquals("s6", plays(story(gone)).getValue(RecapChapter.ARTISTS).id, "it may be on the phone, or be back")
    }

    /** The second artist's page comes after the top artist's, and must not play the same song again. */
    @Test
    fun theSecondArtistsPageDoesNotRepeatThePageBefore() {
        val year =
            recapYear()
                .credit(1, 5)
                .credit(6, 1, 2)
                .credit(2, 5)
                .credit(7, 2)
        val songs = plays(story(year))
        assertEquals("s6", songs.getValue(RecapChapter.ARTISTS).id)
        assertEquals("s7", songs.getValue(RecapChapter.MIX).id)
    }

    @Test
    fun anArtistWithNothingToPlayGetsTheTopSong() =
        assertEquals("s1", plays(story(recapYear().credit(1, 5))).getValue(RecapChapter.ARTISTS).id)

    /** T145: an id that only stands in for a name says nothing about who it is. */
    @Test
    fun aSongWithAStandInIdIsFoundByName() {
        val year = recapYear().credit(1, 5).credit(7, 1)
        val named = year.copy(songItems = year.songItems.map { if (it.id == "s6") it.copy(artists = standIn) else it })
        assertEquals("s6", plays(story(named)).getValue(RecapChapter.ARTISTS).id)
    }

    /** T145: the statistics' id leads nowhere, and only the library has the artist's name on its own. */
    @Test
    fun theLibrarysNamesCountToo() {
        val year = recapYear().credit(1, 5)
        val snapshot =
            year.copy(
                artists = listOf(year.artists.first().copy(id = "elsewhere")) + year.artists.drop(1),
                songItems =
                    year.songItems.map { if (it.id == "s6") it.copy(artists = listOf(ArtistTiny(null, "Artist 1, Guest"))) else it },
            )
        val data = RecapData(snapshot, credits = mapOf("s6" to listOf(HistoryArtistCredit("s6", "a1", "Artist 1", null))))
        val story = RecapStory(data, recapRange(LocalDate(2026, 12, 22)), null, null, RecapChapter.entries.toList())
        assertEquals("s6", plays(story).getValue(RecapChapter.ARTISTS).id)
    }

    /** T148: song [song] is on the year's top album. */
    private fun HistoryStatisticsSnapshot.onTopAlbum(vararg songs: Int): HistoryStatisticsSnapshot =
        copy(songItems = songItems.map { if (it.id.drop(1).toInt() in songs) it.copy(album = songItems.first().album) else it })

    /** The biggest day's page, before it, plays song 5; song 1 is the top song. */
    @Test
    fun theTopAlbumsPagePlaysASongThatWasNotJustHeard() {
        fun played(year: HistoryStatisticsSnapshot) = plays(story(year)).getValue(RecapChapter.ALBUMS).id
        assertEquals("s7", played(recapYear().onTopAlbum(1, 7)))
        assertEquals("s7", played(recapYear().onTopAlbum(1, 5, 7)))
        assertEquals("s1", played(recapYear().onTopAlbum(1)), "the only one there is")
        val gone = recapYear().onTopAlbum(1, 6, 7)
        assertEquals(
            "s7",
            played(gone.copy(songItems = gone.songItems.map { if (it.id == "s6") it.copy(isUnavailable = true) else it })),
        )
    }

    private val standIn = listOf(ArtistTiny("LAabcdefgh", "Artist 1"))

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
