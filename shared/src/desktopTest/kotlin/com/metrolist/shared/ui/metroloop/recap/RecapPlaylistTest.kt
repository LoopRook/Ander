// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import com.metrolist.shared.db.wrappedStatisticsSnapshot
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Save as playlist" and the Home card's facts, against a temporary database with invented songs. */
class RecapPlaylistTest {
    private val today = LocalDate(2026, 12, 22)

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
            val songs = recapPlaylistSongs(database.wrappedStatisticsSnapshot(since, until).songs)
            val id = saveRecapPlaylist(database, "2026 so far", songs).getOrThrow()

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
            assertTrue(saveRecapPlaylist(database, "2026 so far", listOf("s1", "gone")).isFailure)
            assertEquals(null, database.dao().findPlaylistByName("2026 so far"))
        }

    @Test
    fun theCardTellsThisYearsHoursAndNothingWithoutPlays() =
        withTemporaryDatabase { database ->
            RecapCardHolder.load(database, today)
            assertEquals(null, RecapCardHolder.facts)
            database.addSongs(1)
            repeat(3) { database.play("s1", LocalDateTime(2026, 3, 1 + it, 12, 0), 45 * 60_000L) }
            RecapCardHolder.load(database, today)
            assertEquals(RecapAmount(2, RecapUnit.HOURS), RecapCardHolder.facts?.amount)
        }

    private suspend fun MusicDatabase.addSongs(count: Int) {
        dao().upsertSongEntities(
            (1..count).map { SongEntity(id = "s$it", title = "Song $it", inLibrary = LocalDateTime(2026, 1, 1, 0, 0)) },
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

    private fun withTemporaryDatabase(block: suspend (MusicDatabase) -> Unit) =
        runBlocking {
            val directory = Files.createTempDirectory("recap")
            val database = getDesktopDatabaseBuilder(directory.resolve("music.db").toFile()).build()
            try {
                block(database)
            } finally {
                database.close()
                directory.toFile().deleteRecursively()
            }
        }
}
