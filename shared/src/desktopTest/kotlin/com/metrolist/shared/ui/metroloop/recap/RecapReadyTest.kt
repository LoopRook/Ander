// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.wrapped.ReleaseYears
import com.metrolist.shared.ui.wrapped.localReleaseYears
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FRAME_MS = 20L

/** T148: what the story waits for before it opens. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class RecapReadyTest {
    private val today = LocalDate(2026, 12, 22)

    @BeforeTest
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun tearDown() = Settings.replaceSharedForTest(null)

    /** Runs [content] until [done] or for [ms], on a clock of its own, and tells how long that was. */
    private fun show(
        ms: Long,
        done: () -> Boolean = { false },
        content: @Composable () -> Unit,
    ): Long {
        var now = 0L
        runTest {
            val scene = ImageComposeScene(392, 800, Density(1f), coroutineContext = coroutineContext) { MaterialTheme { content() } }
            try {
                while (!done() && now < ms) {
                    scene.render(now * 1_000_000L).close()
                    now += FRAME_MS
                    advanceTimeBy(FRAME_MS)
                    runCurrent()
                }
            } finally {
                scene.close()
            }
        }
        return now
    }

    @Test
    fun theStoryOpensAtOnceWhenEverythingIsIn() {
        val visit = RecapVisit(recapRange(today))
        val openedAfter = show(2_000, { visit.story != null }) { FreezeRecap(visit, fullRecapYear(), ReleaseYears(), complete = true) }
        assertNotNull(visit.story)
        assertTrue(openedAfter <= 5 * FRAME_MS, "opened after $openedAfter ms")
    }

    @Test
    fun theStoryWaitsThreeSecondsForTheOtherPlaysAndNoLonger() {
        val visit = RecapVisit(recapRange(today))
        val openedAfter = show(8_000, { visit.story != null }) { FreezeRecap(visit, fullRecapYear(), ReleaseYears(), complete = false) }
        assertNotNull(visit.story)
        assertTrue(openedAfter in RECAP_SYNC_WAIT_MS..RECAP_SYNC_WAIT_MS + 5 * FRAME_MS, "opened after $openedAfter ms")
    }

    @Test
    fun aYearWithoutPlaysIsNoStory() {
        val visit = RecapVisit(recapRange(today))
        show(200) { FreezeRecap(visit, fullRecapYear(recapYear(0)), ReleaseYears(), complete = true) }
        assertNull(visit.story)
    }

    @Test
    fun theEmptyMessageSaysWhatMayBeMissing() {
        val texts = mutableMapOf<String, String>()
        show(100) {
            texts["plain"] = recapEmptyText(syncFailed = false, lastFmFailed = false)
            texts["youtube"] = recapEmptyText(syncFailed = true, lastFmFailed = false)
            texts["both"] = recapEmptyText(syncFailed = true, lastFmFailed = true)
        }
        val plain = texts.getValue("plain")
        val youtube = texts.getValue("youtube")
        assertTrue(plain.isNotBlank())
        assertTrue(youtube.startsWith(plain) && "YouTube" in youtube.removePrefix(plain), youtube)
        assertTrue(texts.getValue("both").startsWith(youtube) && "Last.fm" in texts.getValue("both").removePrefix(youtube))
    }

    @Test
    fun thePhonesOwnReleaseYearsAreReadBeforeTheStoryOpens() =
        withTemporaryDatabase { database ->
            val dao = database.dao()
            dao.upsertAlbumEntities(listOf(AlbumEntity("MPREb_known", title = "Paper Harbor", year = 1994, songCount = 1, duration = 200)))
            dao.upsertSongEntities(
                listOf(
                    SongEntity("own", "Slow Lantern", year = 2011),
                    SongEntity("byAlbum", "Tin Orchard", albumId = "MPREb_known"),
                    SongEntity("unknown", "Glass Weather", albumId = "MPREb_unknown"),
                ),
            )
            for (id in listOf("own", "byAlbum", "unknown")) {
                dao.insert(Event(songId = id, timestamp = LocalDateTime(2026, 5, 1, 12, 0), playTime = 200_000L))
            }
            val (since, until) = recapRange(today).epochRange()
            val years = database.localReleaseYears(database.recapData(since, until).snapshot, 2026)
            assertEquals(mapOf("own" to 2011, "byAlbum" to 1994), years.songs)
            assertEquals(listOf("MPREb_unknown"), years.unknownAlbums)
        }
}
