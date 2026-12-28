// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.db

import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.recap.withTemporaryDatabase
import com.russhwolf.settings.MapSettings
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** T155: what the days of the History page are counted from. */
class HistoryOutlineTest {
    @BeforeTest
    fun useEmptySettings() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun restoreSettings() = Settings.replaceSharedForTest(null)

    @Test
    fun everySongStandsOnceAtItsNewestPlayAndALimitKeepsTheNewest() =
        withTemporaryDatabase { database ->
            database.dao().upsertSongEntities(listOf("a", "b", "c").map { SongEntity(id = it, title = it, thumbnailUrl = "$it.png") })
            listOf("a" to 1, "b" to 2, "a" to 3, "c" to 4).forEach { (song, day) ->
                database.dao().insert(Event(songId = song, timestamp = LocalDateTime(2026, 12, day, 12, 0), playTime = 60_000L))
            }
            assertEquals(listOf("c.png", "a.png", "b.png"), database.visibleHistoryOutline().map { it.thumbnailUrl })
            assertEquals(listOf("c.png", "a.png"), database.visibleHistoryOutline(limit = 2).map { it.thumbnailUrl })
        }
}
