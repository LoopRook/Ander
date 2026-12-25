// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** "Save as playlist" and the Home card's facts, against a temporary database with invented songs. */
class RecapPlaylistTest {
    private val today = LocalDate(2026, 12, 22)
    private val now = LocalDateTime(2026, 12, 22, 20, 0).toInstant(TimeZone.UTC)

    @BeforeTest
    fun useEmptySettings() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun theYearsFiftyMostHeardSongsBecomeALocalPlaylist() =
        withTemporaryDatabase { database ->
            database.addSongs(60)
            // Song n is heard for n minutes, so the last song leads; one play last year must not count.
            for (n in 1..60) database.play("s$n", LocalDateTime(2026, 5, 1 + n % 28, 12, 0), n * 60_000L)
            database.play("s1", LocalDateTime(2025, 12, 31, 12, 0), 500 * 60_000L)

            val (since, until) = recapRange(today).epochRange()
            val songs = recapPlaylistSongs(database.recapData(since, until).snapshot.songs)
            val id = saveRecapPlaylist(database, 2026, "2026 so far", songs).getOrThrow()

            val saved = database.dao().playlistSongs(id).first()
            assertEquals((60 downTo 11).map { "s$it" }, saved.map { it.map.songId })
            val playlist = database.dao().findPlaylistByName("2026 so far")
            assertEquals(id, playlist?.id)
            assertTrue(playlist?.isLocal == true)
        }

    @Test
    fun aSongThatIsGoneLeavesNoHalfPlaylistBehind() =
        withTemporaryDatabase { database ->
            database.addSongs(1)
            assertTrue(saveRecapPlaylist(database, 2026, "2026 so far", listOf("s1", "gone")).isFailure)
            assertEquals(null, database.dao().findPlaylistByName("2026 so far"))
        }

    @Test
    fun theCardTellsThisYearsHoursAndNothingWithoutPlays() =
        withTemporaryDatabase { database ->
            RecapCardHolder.load(database, today, now)
            assertEquals(null, RecapCardHolder.facts)
            database.addSongs(1)
            repeat(3) { database.play("s1", LocalDateTime(2026, 3, 1 + it, 12, 0), 45 * 60_000L) }
            // Later today does not count yet, as in the recap itself.
            database.play("s1", LocalDateTime(2026, 12, 22, 23, 0), 300 * 60_000L)
            // An empty year is not read again at every visit to Home either.
            RecapCardHolder.load(database, today, now + 59.minutes)
            assertEquals(null, RecapCardHolder.facts)
            RecapCardHolder.load(database, today, now + 60.minutes)
            assertEquals(RecapAmount(2, RecapUnit.HOURS), RecapCardHolder.facts?.amount)
        }

    @Test
    fun theCardTellsTheSameTimeAndCoversAsTheRecap() =
        withTemporaryDatabase { database ->
            database.addSongs(4)
            for (n in 1..4) repeat(5 - n) { database.play("s$n", LocalDateTime(2026, 4, 1 + n, 12 + it, 0), n * n * 60_000L) }
            val (since, until) = recapBounds(today, now)
            val year = database.recapData(since, until).snapshot
            RecapCardHolder.load(database, today, now)
            val facts = RecapCardHolder.facts
            assertEquals(recapAmount(year.totals.playTimeMs, year.totals.playCount), facts?.amount)
            assertEquals(year.songs.mapNotNull { it.thumbnailUrl }.take(2), facts?.covers)
            assertEquals(2, facts?.covers?.size)
        }

    @Test
    fun theCardsFactsAreReadAgainOnlyAfterAnHour() =
        withTemporaryDatabase { database ->
            database.addSongs(1)
            database.play("s1", LocalDateTime(2026, 3, 1, 12, 0), 60 * 60_000L)
            RecapCardHolder.load(database, today, now)
            database.play("s1", LocalDateTime(2026, 3, 2, 12, 0), 60 * 60_000L)
            RecapCardHolder.load(database, today, now + 59.minutes)
            assertEquals(RecapAmount(1, RecapUnit.HOURS), RecapCardHolder.facts?.amount)
            RecapCardHolder.load(database, today, now + 60.minutes)
            assertEquals(RecapAmount(2, RecapUnit.HOURS), RecapCardHolder.facts?.amount)
        }

    @Test
    fun savingTwiceMakesOnePlaylist() =
        withTemporaryDatabase { database ->
            database.addSongs(3)
            assertFalse(isRecapPlaylistSaved(database, 2026))
            // Two taps at once, and one after the screen was opened again with other songs in front.
            val taps =
                List(2) { async(Dispatchers.Default) { saveRecapPlaylist(database, 2026, "2026 so far", listOf("s1", "s2")) } }
            assertTrue(taps.awaitAll().all { it.isSuccess })
            assertTrue(isRecapPlaylistSaved(database, 2026))
            assertFalse(isRecapPlaylistSaved(database, 2027))
            assertTrue(saveRecapPlaylist(database, 2026, "2026 so far", listOf("s3")).isSuccess)

            val playlists = database.dao().allPlaylists().first()
            val playlist = playlists.single()
            assertEquals(listOf("s1", "s2"), database.songsOf(playlist.id))
            // Once it is deleted the year can be saved again.
            database.dao().delete(playlist)
            assertFalse(isRecapPlaylistSaved(database, 2026))
        }

    @Test
    fun thePlaylistIsSavedEvenWhenTheScreenIsLeftAtOnce() =
        withTemporaryDatabase { database ->
            database.addSongs(2)
            val screen = CoroutineScope(Dispatchers.Default + Job())
            val save = screen.launchRecapSave(database, 2026, "2026 so far", listOf("s1", "s2")) {}
            screen.cancel()
            save.join()
            assertTrue(isRecapPlaylistSaved(database, 2026))
            assertEquals(listOf("s1", "s2"), database.songsOf(recapPlaylistId(2026)))
        }

    private suspend fun MusicDatabase.offers(
        wholeYear: Boolean = true,
        songs: List<String> = listOf("s1", "s2", "s3", "s4"),
    ) = recapSaveState(this, 2026, wholeYear, if (wholeYear) "Your 2026" else "2026 so far", "2026 so far", songs)

    /**
     * T148: the owner's own order and songs stay, and what is missing comes after them. A song of the year that they took out
     * themselves comes back: nothing tells it from one that was never there.
     */
    @Test
    fun aSoFarPlaylistIsBroughtUpToDateAndKeepsTheUsersOrder() =
        withTemporaryDatabase { database ->
            database.addSongs(5)
            assertEquals(RecapSave.READY, database.offers())
            // Saved in autumn; the user added song 5 and put song 2 first.
            saveRecapPlaylist(database, 2026, "2026 so far", listOf("s2", "s5", "s1")).getOrThrow()
            assertEquals(RecapSave.SAVED, database.offers(wholeYear = false), "the year still goes on")
            assertEquals(RecapSave.UPDATE, database.offers())
            repeat(2) { updateRecapPlaylist(database, 2026, "Your 2026", "2026 so far", listOf("s1", "s2", "s3", "s4")).getOrThrow() }
            assertEquals(listOf("s2", "s5", "s1", "s3", "s4"), database.songsOf(recapPlaylistId(2026)))
            val playlist =
                database
                    .dao()
                    .allPlaylists()
                    .first()
                    .single()
            assertEquals("Your 2026", playlist.name)
            assertEquals(RecapSave.SAVED, database.offers())
        }

    /** Linked to YouTube, before the recap opened or while it was open. */
    @Test
    fun aPlaylistThatIsAlsoOnYouTubeIsLeftAlone() =
        withTemporaryDatabase { database ->
            database.addSongs(4)
            saveRecapPlaylist(database, 2026, "2026 so far", listOf("s1")).getOrThrow()
            val dao = database.dao()
            dao.update(
                dao
                    .allPlaylists()
                    .first()
                    .single()
                    .copy(browseId = "PLinvented"),
            )
            assertEquals(RecapSave.SAVED, database.offers())
            updateRecapPlaylist(database, 2026, "Your 2026", "2026 so far", listOf("s1", "s2")).getOrThrow()
            assertEquals(listOf("s1"), database.songsOf(recapPlaylistId(2026)))
            assertEquals(
                "2026 so far",
                dao
                    .allPlaylists()
                    .first()
                    .single()
                    .name,
            )
        }

    @Test
    fun aPlaylistThatWasDeletedMeanwhileIsMadeAnew() =
        withTemporaryDatabase { database ->
            database.addSongs(4)
            saveRecapPlaylist(database, 2026, "2026 so far", listOf("s1")).getOrThrow()
            assertEquals(RecapSave.UPDATE, database.offers())
            val dao = database.dao()
            dao.delete(dao.allPlaylists().first().single())
            updateRecapPlaylist(database, 2026, "Your 2026", "2026 so far", listOf("s3", "s2")).getOrThrow()
            assertEquals(listOf("s3", "s2"), database.songsOf(recapPlaylistId(2026)))
            assertEquals(
                "Your 2026",
                dao
                    .allPlaylists()
                    .first()
                    .single()
                    .name,
            )
            assertEquals(RecapSave.SAVED, database.offers(songs = listOf("s3", "s2")))
        }

    @Test
    fun aNameTheUserGaveStays() =
        withTemporaryDatabase { database ->
            database.addSongs(4)
            saveRecapPlaylist(database, 2026, "Road trip", listOf("s1")).getOrThrow()
            val dao = database.dao()
            dao.update(
                dao
                    .allPlaylists()
                    .first()
                    .single()
                    .copy(createdAt = LocalDateTime(2026, 10, 3, 12, 0)),
            )
            assertEquals(RecapSave.UPDATE, database.offers())
            updateRecapPlaylist(database, 2026, "Your 2026", "2026 so far", listOf("s1", "s2")).getOrThrow()
            assertEquals(
                "Road trip",
                dao
                    .allPlaylists()
                    .first()
                    .single()
                    .name,
            )
            assertEquals(RecapSave.SAVED, database.offers(songs = listOf("s1", "s2")))
        }

    @Test
    fun aPlaylistOfTheWholeYearIsOnlyOpened() =
        withTemporaryDatabase { database ->
            database.addSongs(4)
            saveRecapPlaylist(database, 2026, "Your 2026", listOf("s1")).getOrThrow()
            assertEquals(RecapSave.SAVED, database.offers())
        }

    @Test
    fun anUpdateThatFailsChangesNothing() =
        withTemporaryDatabase { database ->
            database.addSongs(2)
            saveRecapPlaylist(database, 2026, "2026 so far", listOf("s1")).getOrThrow()
            assertTrue(updateRecapPlaylist(database, 2026, "Your 2026", "2026 so far", listOf("s2", "gone")).isFailure)
            assertEquals(listOf("s1"), database.songsOf(recapPlaylistId(2026)))
            assertEquals(RecapSave.UPDATE, database.offers())
        }

    private suspend fun MusicDatabase.songsOf(playlistId: String): List<String> {
        val songs = dao().playlistSongs(playlistId).first()
        return songs.map { it.map.songId }
    }

    private suspend fun MusicDatabase.addSongs(count: Int) {
        dao().upsertSongEntities(
            (1..count).map {
                SongEntity(
                    id = "s$it",
                    title = "Song $it",
                    thumbnailUrl = "https://example.com/$it.png",
                    inLibrary = LocalDateTime(2026, 1, 1, 0, 0),
                )
            },
        )
        dao().upsertArtistEntities(listOf(ArtistEntity(id = "UCA", name = "Dune Telegraph")))
        dao().upsertSongArtists((1..count).map { SongArtistMap(songId = "s$it", artistId = "UCA", position = 0) })
    }

    private suspend fun MusicDatabase.play(
        songId: String,
        at: LocalDateTime,
        playTime: Long,
    ) {
        dao().insert(Event(songId = songId, timestamp = at, playTime = playTime))
    }
}
