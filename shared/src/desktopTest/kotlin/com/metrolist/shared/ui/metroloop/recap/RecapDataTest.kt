// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.api.lastfm.LastFmListen
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.HistorySnapshot
import com.metrolist.shared.db.entities.PodcastEntity
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.wrappedStatisticsSnapshot
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** T139: the recap's own numbers, against a temporary database with invented songs and shows. */
class RecapDataTest {
    private val bounds = recapRange(LocalDate(2026, 12, 22)).epochRange()

    @BeforeTest
    fun useEmptySettings() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() {
        Settings.replaceSharedForTest(null)
    }

    private suspend fun MusicDatabase.year(lastFm: List<LastFmListen> = emptyList()) = recapData(bounds.first, bounds.second, lastFm)

    /** Song n is by artist n. */
    private suspend fun MusicDatabase.addSongs(vararg numbers: Int) {
        dao().upsertSongEntities(numbers.map { SongEntity(id = "s$it", title = "Song $it", thumbnailUrl = "https://example.com/$it.png") })
        dao().upsertArtistEntities(numbers.map { ArtistEntity(id = "UC$it", name = "Artist $it") })
        dao().upsertSongArtists(numbers.map { SongArtistMap(songId = "s$it", artistId = "UC$it", position = 0) })
    }

    private suspend fun MusicDatabase.addEpisode(
        id: String,
        show: Int?,
    ) {
        dao().upsertSongEntities(
            listOf(
                SongEntity(
                    id = id,
                    title = "Episode $id",
                    thumbnailUrl = "https://example.com/$id.png",
                    albumId = show?.let { "MPSP$it" },
                    albumName = show?.let { "Show $it" },
                    isEpisode = true,
                ),
            ),
        )
        dao().upsertArtistEntities(listOf(ArtistEntity(id = "UCP$show", name = "Host $show")))
        dao().upsertSongArtists(listOf(SongArtistMap(songId = id, artistId = "UCP$show", position = 0)))
    }

    private suspend fun MusicDatabase.play(
        songId: String,
        month: Int,
        minutes: Int,
        day: Int = 10,
        hour: Int = 12,
        year: Int = 2026,
    ) = dao().insert(Event(songId = songId, timestamp = LocalDateTime(year, month, day, hour, 0), playTime = minutes * 60_000L))

    private suspend fun MusicDatabase.addPodcasts() {
        addSongs(1, 2)
        play("s1", 3, 30)
        play("s2", 4, 20)
        addEpisode("e1", 1)
        addEpisode("e2", 1)
        addEpisode("e3", 2)
        play("e1", 3, 90)
        play("e2", 5, 40)
        play("e2", 5, 20, day = 11)
        play("e3", 6, 120)
    }

    @Test
    fun podcastsStayOutOfTheMusic() =
        withTemporaryDatabase { database ->
            database.addPodcasts()
            val year = database.year()
            assertEquals(listOf("s1", "s2"), year.snapshot.songs.map { it.songId })
            assertEquals(listOf("Artist 1", "Artist 2"), year.snapshot.artists.map { it.name })
            assertEquals(50 * 60_000L, year.snapshot.totals.playTimeMs)
            assertEquals(2, year.snapshot.totals.playCount)
            assertEquals(2, year.snapshot.daily.size)
            assertEquals(listOf(Month.MARCH, Month.APRIL), year.months.map { it.month })
            assertEquals(50 * 60L, year.hourSeconds.sum())
            assertEquals(50 * 60_000L, year.sessions.sumOf { it.playTimeMs })
        }

    @Test
    fun thePodcastsPageHasShowsAndTheLongestHeardEpisode() =
        withTemporaryDatabase { database ->
            database.addPodcasts()
            database.dao().insert(
                PodcastEntity(
                    id = "MPSP1",
                    title = "Show 1",
                    thumbnailUrl = "https://example.com/show.png",
                    bookmarkedAt = LocalDateTime(2026, 1, 1, 0, 0),
                ),
            )
            val podcasts = assertNotNull(database.year().podcasts)
            assertEquals(listOf("Show 1" to 150, "Show 2" to 120), podcasts.shows.map { it.name to (it.timeMs / 60_000).toInt() })
            assertEquals(listOf(2, 1), podcasts.shows.map { it.episodes })
            // A followed show has a picture of its own; another one borrows its episode's.
            val pictures = podcasts.shows.map { it.thumbnailUrl }
            assertEquals(listOf<String?>("https://example.com/show.png", "https://example.com/e3.png"), pictures)
            assertEquals("e3" to "Show 2", podcasts.episode.songId to podcasts.episodeShow)
            assertEquals(270 * 60_000L, podcasts.timeMs)
            assertEquals(4, podcasts.plays)
        }

    @Test
    fun wrappedStillCountsEverything() =
        withTemporaryDatabase { database ->
            database.addPodcasts()
            val wrapped = database.wrappedStatisticsSnapshot(bounds.first, bounds.second)
            assertEquals(listOf("e3", "e1", "e2", "s1", "s2"), wrapped.songs.map { it.songId })
            assertEquals(320 * 60_000L, wrapped.totals.playTimeMs)
        }

    /** A music video from a watch-later list is marked as an episode, but it names no show. */
    @Test
    fun aMusicVideoMarkedAsAnEpisodeIsMusic() =
        withTemporaryDatabase { database ->
            database.addEpisode("v1", null)
            database.play("v1", 3, 4)
            val year = database.year()
            assertEquals(listOf("v1"), year.snapshot.songs.map { it.songId })
            assertNull(year.podcasts)
        }

    @Test
    fun aScrobbledEpisodeDoesNotComeBackAsMusic() =
        withTemporaryDatabase { database ->
            database.addPodcasts()
            val at = LocalDateTime(2026, 6, 10, 12, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()
            val year =
                database.year(
                    listOf(
                        LastFmListen("Episode e3", "Host 2", null, at, null),
                        LastFmListen("Elsewhere", "Artist 9", null, at + 40 * 86_400_000L, null),
                    ),
                )
            val titles = year.snapshot.songs.map { it.title }
            assertEquals(listOf("Elsewhere", "Song 1", "Song 2"), titles.sorted())
        }

    @Test
    fun hiddenPodcastsHaveNoPageAndStayOutOfTheMusic() =
        withTemporaryDatabase { database ->
            database.addPodcasts()
            Settings.shared.hidePodcasts = true
            val year = database.year()
            assertNull(year.podcasts)
            assertEquals(2, year.snapshot.songs.size)
        }

    @Test
    fun eachMonthHasItsMostHeardSong() =
        withTemporaryDatabase { database ->
            database.addSongs(1, 2, 3)
            // In January two shorter listens of song 2 beat one long one of song 1.
            database.play("s1", 1, 5)
            database.play("s2", 1, 3)
            database.play("s2", 1, 3, day = 20)
            database.play("s3", 6, 2)
            database.play("s1", 9, 1)
            // Last year's December does not count.
            database.play("s3", 12, 60, year = 2025)
            val months = database.year().months
            assertEquals(
                listOf("JANUARY s2 11 3", "JUNE s3 2 1", "SEPTEMBER s1 1 1"),
                months.map { "${it.month} ${it.song.songId} ${it.timeMs / 60_000} ${it.plays}" },
            )
        }

    /** [plays] of artist 1 last year, the first of them in [month]. */
    private suspend fun MusicDatabase.lastYear(
        month: Int,
        plays: Int,
    ) = repeat(plays) { play("s1", month, 3, day = 1 + it % 28, hour = it / 28, year = 2025) }

    @Test
    fun newFindsAreTheArtistsNotHeardBeforeTheYear() =
        withTemporaryDatabase { database ->
            database.addSongs(1, 2, 3)
            database.lastYear(9, 50)
            database.play("s1", 2, 50)
            database.play("s2", 5, 10)
            database.play("s2", 3, 10)
            database.play("s3", 4, 30)
            val finds = assertNotNull(database.year().finds)
            assertEquals(listOf("Artist 3 APRIL", "Artist 2 MARCH"), finds.map { "${it.artist.name} ${it.since}" })
        }

    private suspend fun MusicDatabase.name(
        artist: Int,
        name: String,
    ) = dao().upsertArtistEntities(listOf(ArtistEntity(id = "UC$artist", name = name)))

    @Test
    fun aNewArtistMayHavePartOfAnOldNamesWords() =
        withTemporaryDatabase { database ->
            database.addSongs(1, 2, 3)
            database.name(1, "Oak & Fern, The Pair")
            database.name(2, "Oak")
            database.lastYear(9, 50)
            database.play("s1", 2, 50)
            database.play("s2", 3, 10)
            database.play("s3", 4, 5)
            val year = database.year()
            assertEquals(listOf("Oak", "Artist 3"), year.finds?.map { it.artist.name })
            assertEquals(3, year.artists)
        }

    /** What was heard before is kept, but not when that history itself changes. */
    @Test
    fun moreHistoryFromBeforeTheYearIsNoticed() =
        withTemporaryDatabase { database ->
            database.addSongs(1, 2, 3)
            database.lastYear(9, 50)
            database.play("s2", 3, 10)
            assertEquals(listOf("Artist 2"), database.year().finds?.map { it.artist.name })
            database.play("s3", 4, 5)
            assertEquals(listOf("Artist 2", "Artist 3"), database.year().finds?.map { it.artist.name })
            database.play("s2", 10, 3, year = 2025)
            assertEquals(listOf("Artist 3"), database.year().finds?.map { it.artist.name })
        }

    @Test
    fun theTopFiveArtistsAreToldApartAndASongByTwoCountsOnce() =
        withTemporaryDatabase { database ->
            database.addSongs(1, 2, 3, 4, 5, 6, 7)
            database.name(1, "Oak")
            // Not one of the five, though the name begins like the first of them.
            database.name(7, "Oak, The Tree")
            database.dao().upsertSongArtists(listOf(SongArtistMap(songId = "s1", artistId = "UC2", position = 1)))
            for ((song, minutes) in listOf("s1" to 60, "s2" to 50, "s3" to 40, "s4" to 30, "s5" to 20, "s6" to 10, "s7" to 5)) {
                database.play(song, 3, minutes)
            }
            assertEquals(200 * 60_000L, database.year().topArtistsMs)
        }

    @Test
    fun artistsFromLastFmAloneAreNotAmongTheOnesLookedUp() =
        withTemporaryDatabase { database ->
            database.addSongs(1, 2)
            database.lastYear(9, 50)
            database.play("s2", 3, 10)
            val at = LocalDateTime(2026, 6, 10, 12, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()
            val year = database.year(listOf(LastFmListen("Elsewhere", "Artist 9", null, at, null)))
            assertEquals(2, year.snapshot.artists.size)
            assertEquals(1, year.artists)
            assertEquals(1, year.finds?.size)
        }

    @Test
    fun aYearOfPodcastsAloneHasNoMusic() =
        withTemporaryDatabase { database ->
            database.addEpisode("e1", 1)
            database.play("e1", 3, 90)
            val year = database.year()
            assertEquals(0, year.snapshot.totals.playCount)
            assertEquals(0, year.artists)
            assertEquals(1, year.podcasts?.plays)
        }

    @Test
    fun withoutEnoughHistoryNobodyIsCalledNew() {
        for ((month, plays) in listOf(9 to 49, 11 to 60, 9 to 0)) {
            withTemporaryDatabase { database ->
                database.addSongs(1, 2)
                database.lastYear(month, plays)
                database.play("s2", 3, 10)
                assertNull(database.year().finds, "$plays plays since month $month")
            }
        }
    }

    /** What the top artist's page plays, and who the statistics say the top artist is. */
    private suspend fun MusicDatabase.topArtistsSong(): Pair<String, String> {
        val story = RecapStory(year(), recapRange(LocalDate(2026, 12, 22)), null, null, RecapChapter.entries.toList())
        return story.artists.first().name to recapChapterSongs(story)[RecapChapter.ARTISTS.ordinal].id
    }

    /** Other people's songs are the year's first ones; songs 5 to 7 together make "Star" the top artist. */
    private suspend fun MusicDatabase.addStar(credit: suspend (song: String) -> Unit) {
        addSongs(1, 2, 3, 4)
        for (n in 1..4) play("s$n", n, 60 - n)
        for (n in 5..7) {
            dao().upsertSongEntities(listOf(SongEntity(id = "s$n", title = "Song $n")))
            credit("s$n")
            play("s$n", n, 40 - n)
        }
    }

    /** T145: YouTube knows one artist by two ids, and a song can be stored with both. */
    @Test
    fun theTopArtistsPageKnowsAnArtistWithTwoIds() {
        for (order in listOf(listOf("UCa", "UCb"), listOf("UCb", "UCa"))) {
            withTemporaryDatabase { database ->
                database.dao().upsertArtistEntities(order.map { ArtistEntity(id = it, name = "Star") })
                database.addStar { song ->
                    database.dao().upsertSongArtists(order.mapIndexed { place, id -> SongArtistMap(song, id, place) })
                }
                assertEquals("Star" to "s5", database.topArtistsSong())
            }
        }
    }

    /** T145: with two ids, their own song still comes before a more heard one that only features them. */
    @Test
    fun anArtistWithTwoIdsPlaysTheirOwnSongBeforeAGuestSong() =
        withTemporaryDatabase { database ->
            database.dao().upsertArtistEntities(listOf("UCa", "UCb").map { ArtistEntity(id = it, name = "Star") })
            database.addStar { song ->
                database.dao().upsertSongArtists(listOf("UCa", "UCb").mapIndexed { place, id -> SongArtistMap(song, id, place) })
            }
            database.dao().upsertSongArtists(listOf("UCa", "UCb").mapIndexed { place, id -> SongArtistMap("s2", id, place + 1) })
            assertEquals("Star" to "s5", database.topArtistsSong())
        }

    /** T145: song 2 is by somebody else called Star, whom the library knows by another id. */
    @Test
    fun aNamesakesSongIsNotTheTopArtists() =
        withTemporaryDatabase { database ->
            database.dao().upsertArtistEntities(listOf(ArtistEntity(id = "UCa", name = "Star")))
            database.addStar { song -> database.dao().upsertSongArtists(listOf(SongArtistMap(song, "UCa", 0))) }
            database.dao().upsertArtistEntities(listOf(ArtistEntity(id = "UC2", name = "Star", isLocal = true)))
            assertEquals("Star" to "s5", database.topArtistsSong())
        }

    /** T145: an artist stored as local has an id in the statistics, but none on their songs. */
    @Test
    fun theTopArtistsPageKnowsAnArtistStoredAsLocal() =
        withTemporaryDatabase { database ->
            database.dao().upsertArtistEntities(listOf(ArtistEntity(id = "UCa", name = "Star", isLocal = true)))
            database.addStar { song -> database.dao().upsertSongArtists(listOf(SongArtistMap(song, "UCa", 0))) }
            assertEquals("Star" to "s5", database.topArtistsSong())
        }

    /** T145: the last play of a song may name its artists differently ("Star, Guest" in one piece) than the others. */
    @Test
    fun theTopArtistsPageKnowsASongWhoseLastPlayNamesTheArtistDifferently() =
        withTemporaryDatabase { database ->
            database.dao().upsertArtistEntities(listOf(ArtistEntity(id = "UCa", name = "Star")))
            database.addStar { song ->
                database.dao().upsertSongArtists(listOf(SongArtistMap(song, "UCa", 0)))
                val last = Event(songId = song, timestamp = LocalDateTime(2026, 11, 10, 12, 0), playTime = 1_000L)
                val id = database.dao().insert(last)
                val names = "Star, Guest"
                database.dao().insert(HistorySnapshot(id, "Song", names, null, null, null, artistNamesJson = "[\"$names\"]"))
            }
            assertEquals("Star" to "s5", database.topArtistsSong())
        }
}
