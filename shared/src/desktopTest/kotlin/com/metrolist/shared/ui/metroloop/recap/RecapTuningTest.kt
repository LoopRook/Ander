// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T139: the tuning log has the page's own numbers, no names, and stays out of a release build. */
class RecapTuningTest {
    private val range = recapRange(LocalDate(2026, 12, 22))

    /** 21 hours of podcasts beside 30 of music, half of the night kind. */
    private val year =
        fullRecapYear(recapYear(timeMs = 30 * HOUR)).let {
            RecapData(it.snapshot, it.months, it.finds, it.podcasts, List(24) { hour -> if (hour in 20..23) 27_000L else 0L })
        }
    private val songYears = (1..8).associate { "s$it" to 2000 + it }

    @BeforeTest
    fun useEmptySettings() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun restoreSettings() {
        Settings.replaceSharedForTest(null)
    }

    private fun logged(): List<String> {
        var lines = emptyList<String>()
        withTemporaryDatabase { database ->
            database.dao().upsertSongEntities(listOf(SongEntity(id = "s1", title = "Song 1")))
            for (date in listOf(LocalDateTime(2025, 3, 4, 12, 0), LocalDateTime(2026, 5, 6, 12, 0))) {
                database.dao().insert(Event(songId = "s1", timestamp = date, playTime = 60_000L))
            }
            lines = database.recapTuning(year, range, songYears)
        }
        return lines
    }

    /** The compiler leaves out what follows a build type that is off, so the numbers may be asked for in that one line only. */
    @Test
    fun aReleaseBuildLogsNothing() {
        val sources = File("src/commonMain/kotlin/com/metrolist/shared/ui")
        val files = sources.walkTopDown().filter { it.extension == "kt" }.toList()
        val lines = files.flatMap { it.readLines() }.map(String::trim)
        val uses = lines.filter { "recapTuning(" in it && "fun " !in it && !it.startsWith("return ") }
        assertEquals(listOf("""if (BuildConfig.DEBUG) YtLogger.d(TAG, recapTuning(data, range, songYears).joinToString("\n"))"""), uses)
    }

    @Test
    fun theLogTellsHowMuchHistoryThereIs() {
        val log = logged()
        assertTrue("history starts 2025-03-04" in log, "$log")
        assertTrue("music plays before the year: 1, new artists: 5 of 8" in log, "$log")
        assertTrue("music: 40 plays, 30.0 hours, 8 artists" in log, "$log")
        assertTrue("podcasts: 27 plays, 21.0 hours" in log, "$log")
        assertTrue("songs with a release year: 8 of 8" in log, "$log")
    }

    @Test
    fun theLogScoresEveryTypeAndNamesTheOnesOnThePage() {
        val log = logged()
        val types = recapTypeSet(2026, RECAP_TYPE_SETS)
        val personality = recapPersonality(recapReadings(year, range, songYears), types)
        for (type in types) assertEquals(1, log.count { it.startsWith("${type.id}: ") }, type.id)
        // 21 of 51 hours, and 2 of the 4 hours of the day that were played.
        assertTrue("talker: 0.779 = PODCAST_SHARE 0.412 scores 0.779 (0 at 0.1, 1 at 0.5)" in log, "$log")
        assertTrue("night_owl: 1.0 = NIGHT_SHARE 0.5 scores 1.0 (0 at 0.15, 1 at 0.45)" in log, "$log")
        assertTrue("shown first (from 0.25): ${personality?.first?.type?.id}" in log, "$log")
        assertTrue("shown second (from 0.5): ${personality?.second?.type?.id}" in log, "$log")
    }

    @Test
    fun theLogHasNoNames() {
        val log = logged().joinToString("\n")
        for (name in listOf("Song \\d", "Artist \\d", "Album \\d", "Show \\d", "Episode \\d", "\\bs\\d", "\\ba\\d")) {
            assertTrue(!Regex(name).containsMatchIn(log), "$name in $log")
        }
    }
}
