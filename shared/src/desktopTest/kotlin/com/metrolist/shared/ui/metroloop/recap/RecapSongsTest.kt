// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryAlbumStatistic
import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.HistoryTotals
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.wrapped.WrappedChapter
import com.metrolist.shared.ui.wrapped.wrappedChapterSongs
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** T136: the music belongs to the page. Song n is by artist n, on album n, and has its own cover. */
class RecapSongsTest {
    private val chapters = WrappedChapter.entries.toList()

    private fun year(
        songs: Int,
        unplayable: Int? = null,
    ): HistoryStatisticsSnapshot =
        HistoryStatisticsSnapshot(
            (1..songs).map {
                HistoryStatGroup("s$it", "Song $it", "Artist $it", null, "Album $it", "b$it", "cover$it", true, 5, 200_000L, 0, 0, 200)
            },
            (1..songs).map { HistoryArtistStatistic("Artist $it", 5, 200_000L, "face$it", "a$it") },
            (1..songs).map { HistoryAlbumStatistic("Album $it", "Artist $it", "cover$it", 5, 200_000L, "b$it") },
            HistoryTotals(5 * songs, 200_000L * songs),
            emptyList(),
            emptyList(),
            songItems =
                (1..songs).filter { it != unplayable }.map {
                    SongItem("s$it", "Song $it", "cover$it", listOf(ArtistTiny("a$it", "Artist $it")), AlbumTiny("b$it", "Album $it"))
                },
        )

    private fun plays(snapshot: HistoryStatisticsSnapshot): Map<WrappedChapter, SongItem> {
        val songs = recapChapterSongs(snapshot, chapters, wrappedChapterSongs(snapshot, chapters))
        assertEquals(chapters.size, songs.size, "every page has its own place in the soundtrack")
        return chapters.zip(songs).toMap()
    }

    @Test
    fun aPageAboutASongPlaysTheSongWhoseCoverItShows() {
        for (count in listOf(1, 3, 8)) {
            val snapshot = year(count)
            val story = RecapStory(snapshot, recapRange(LocalDate(2026, 12, 22)), chapters, null)
            for ((chapter, song) in plays(snapshot)) {
                if (recapSongPlace(chapter) != null) assertEquals(story.cover(chapter), song.thumbnail, "$chapter of $count songs")
            }
        }
    }

    @Test
    fun aPageAboutAnArtistOrAlbumPlaysASongOfTheirs() {
        val songs = plays(year(8))
        assertEquals("s1", songs.getValue(WrappedChapter.ARTISTS).id)
        assertEquals("s2", songs.getValue(WrappedChapter.MIX).id)
        assertEquals("s1", songs.getValue(WrappedChapter.ALBUMS).id)
        assertEquals("s1", songs.getValue(WrappedChapter.SUMMARY).id)
    }

    /** A song that is only known from Last.fm has a cover but nothing to play. */
    @Test
    fun anotherSongPlaysWhereTheShownOneCannot() {
        val songs = plays(year(8, unplayable = 2))
        assertEquals(false, songs.values.any { it.id == "s2" })
        assertEquals("s3", songs.getValue(WrappedChapter.HOURS).id)
    }

    @Test
    fun aYearWithNothingToPlayHasNoSoundtrack() {
        val snapshot = year(1, unplayable = 1)
        assertEquals(emptyList(), recapChapterSongs(snapshot, chapters, wrappedChapterSongs(snapshot, chapters)))
    }
}
