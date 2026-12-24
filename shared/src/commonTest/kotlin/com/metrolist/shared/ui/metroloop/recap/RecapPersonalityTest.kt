// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryBucket
import com.metrolist.shared.db.HistorySession
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.HistoryTotals
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_line_talker
import com.metrolist.shared.generated.resources.metroloop_recap_type_talker
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** T139: which type leads, which comes second, and when nothing is said at all. Every listener here is invented. */
class RecapPersonalityTest {
    private val range = recapRange(LocalDate(2026, 12, 22))
    private val types = recapTypeSet(2026, RECAP_TYPE_SETS)

    /**
     * Someone who fits no type: 100 hours, 2,000 plays of 100 songs by 100 artists, music in the afternoon, short sessions, on
     * every third day, nothing old and nobody new.
     */
    private class Listener {
        var musicMs = 100 * HOUR
        var plays = 2_000
        var artists = 100
        var topFive = 0.05
        var night = 0.0
        var morning = 0.0
        var longSessions = 0
        var old: Double? = null
        var newArtists: Int? = null
        var podcastMs = 0L
        var everyDays = 3

        /** Every so many days one goes by without music; 0 for never. */
        var daysOff = 0

        fun songs(): List<HistoryStatGroup> =
            (1..100).map { n ->
                val share = if (n <= 5) topFive / 5 else (1 - topFive) / 95
                recapSong(n, (musicMs * share).toLong(), plays / 100)
            }

        /** Song n came out in 1990 or 2020, so that [old] of the time is old. */
        fun years(): Map<String, Int> {
            val share = old ?: return emptyMap()
            var sum = 0.0
            return songs().reversed().associate { song ->
                sum += song.playTimeMs
                song.songId to if (sum <= share * musicMs + 1) 1990 else 2020
            }
        }

        fun data(range: StatisticsDateRange): RecapData {
            val seconds = musicMs / 1000
            val hours = MutableList(24) { 0L }
            hours[23] = (seconds * night).toLong()
            hours[7] = (seconds * morning).toLong()
            hours[15] = seconds - hours[23] - hours[7]
            val days =
                generateSequence(LocalDate(2026, 1, 1)) { it.plus(everyDays, DateTimeUnit.DAY) }
                    .takeWhile { it <= range.end }
                    .filter { daysOff == 0 || it.dayOfYear % daysOff != 0 }
            val long = List(longSessions) { HistorySession(0, 40, 2 * HOUR) }
            val short = ((musicMs - longSessions * 2 * HOUR) / HOUR).toInt()
            return RecapData(
                HistoryStatisticsSnapshot(
                    songs(),
                    (1..artists).map { HistoryArtistStatistic("Artist $it", 1, 1, null, "a$it") },
                    emptyList(),
                    HistoryTotals(plays, musicMs),
                    days.map { HistoryBucket(it.toString(), 5) }.toList(),
                    emptyList(),
                ),
                finds = newArtists?.let { count -> (1..count).map(::recapFind) },
                podcasts = podcastMs.takeIf { it > 0 }?.let { recapPodcastYear(timeMs = it) },
                hourSeconds = hours,
                sessions = long + List(short) { HistorySession(0, 20, HOUR) },
                topArtistsMs = songs().take(5).sumOf { it.playTimeMs },
            )
        }
    }

    private fun listener(change: Listener.() -> Unit) = Listener().apply(change)

    private fun Listener.personality() = recapPersonality(recapReadings(data(range), range, years()), types)

    /** For each type, someone who is that and nothing else. */
    private val pure: Map<String, Listener.() -> Unit> =
        mapOf(
            "talker" to { podcastMs = 80 * HOUR },
            "time_traveler" to { old = 0.75 },
            "early_riser" to { morning = 0.42 },
            "night_owl" to { night = 0.42 },
            "marathoner" to { longSessions = 32 },
            "loyalist" to { topFive = 0.65 },
            "explorer" to {
                artists = 900
                newArtists = 450
            },
            "everyday" to { everyDays = 1 },
        )

    @Test
    fun theListenersCoverEveryType() = assertEquals(types.map { it.id }, pure.keys.toList())

    @Test
    fun someoneWhoFitsNothingHasNoPage() = assertNull(listener {}.personality())

    @Test
    fun everyTypeCanComeFirst() {
        for ((id, change) in pure) {
            val found = assertNotNull(listener(change).personality(), id)
            assertEquals(id, found.first.type.id)
            assertNull(found.second, "$id: ${found.second?.type?.id}")
        }
    }

    @Test
    fun everyTypeCanComeSecond() {
        // A little less of the type, beside someone who is all of another.
        val less: Map<String, Listener.() -> Unit> =
            mapOf(
                "talker" to { podcastMs = 55 * HOUR },
                "time_traveler" to { old = 0.6 },
                "early_riser" to { morning = 0.33 },
                "night_owl" to { night = 0.33 },
                "marathoner" to { longSessions = 25 },
                "loyalist" to { topFive = 0.5 },
                "explorer" to {
                    artists = 600
                    newArtists = 210
                },
                "everyday" to {
                    everyDays = 1
                    daysOff = 8
                },
            )
        for ((id, change) in less) {
            val leader = if (id == "night_owl") "loyalist" else "night_owl"
            val strong: Listener.() -> Unit = { if (leader == "loyalist") topFive = 0.7 else night = 0.45 }
            val found = assertNotNull(listener(change).apply(strong).personality(), id)
            assertEquals(leader to id, found.first.type.id to found.second?.type?.id)
        }
    }

    @Test
    fun aTieAlwaysGoesToTheRarerType() {
        val tie = types.associate { type -> type.measures.first().let { it.signal to RecapReading(it.full, listOf(RecapNumber.Count(1))) } }
        repeat(3) {
            val found = assertNotNull(recapPersonality(tie, types))
            assertEquals("talker" to "time_traveler", found.first.type.id to found.second?.type?.id)
        }
        val swapped = assertNotNull(recapPersonality(tie, types.reversed()))
        assertEquals("everyday", swapped.first.type.id)
    }

    @Test
    fun aLittleListeningSaysNothing() {
        val owl = pure.getValue("night_owl")
        assertNotNull(listener(owl).apply { musicMs = 5 * HOUR }.personality())
        assertNull(listener(owl).apply { musicMs = 5 * HOUR - 1 }.personality())
        val data = listener(owl).data(range)

        fun with(plays: Int): RecapData {
            val snapshot = data.snapshot.copy(totals = HistoryTotals(plays, 100 * HOUR))
            return RecapData(snapshot, hourSeconds = data.hourSeconds, sessions = data.sessions)
        }
        assertNotNull(recapPersonality(recapReadings(with(50), range, emptyMap()), types))
        assertNull(recapPersonality(recapReadings(with(49), range, emptyMap()), types))
    }

    /** Music is not judged by the little there is of it beside many podcasts. */
    @Test
    fun aTalkerWithAFewSongsIsNoNightOwl() {
        val talker =
            listener {
                musicMs = HOUR / 2
                podcastMs = 60 * HOUR
                night = 1.0
            }
        val found = assertNotNull(talker.personality())
        assertEquals("talker", found.first.type.id)
        assertNull(found.second)
    }

    @Test
    fun theFirstNeedsAQuarterAndTheSecondAHalf() {
        fun type(id: String) =
            RecapType(
                id,
                Res.string.metroloop_recap_type_talker,
                listOf(RecapMeasure(RecapSignal.valueOf(id), 0.0, 1.0, RecapLine.Plain(Res.string.metroloop_recap_line_talker))),
            )
        val two = listOf(type("NIGHT_SHARE"), type("DAYS_SHARE"))

        fun of(
            first: Double,
            second: Double,
        ) = recapPersonality(
            mapOf(RecapSignal.NIGHT_SHARE to RecapReading(first, emptyList()), RecapSignal.DAYS_SHARE to RecapReading(second, emptyList())),
            two,
        )
        assertNull(of(0.24, 0.0))
        assertEquals("NIGHT_SHARE", of(0.25, 0.0)?.first?.type?.id)
        assertNull(assertNotNull(of(0.9, 0.49)).second)
        assertEquals("DAYS_SHARE", of(0.9, 0.5)?.second?.type?.id)
    }

    @Test
    fun aYearWithoutItsOwnSetUsesTheLatestBeforeIt() {
        val sets = mapOf(2026 to "first", 2029 to "second")
        val found = listOf(2025, 2026, 2028, 2029, 2040).map { recapTypeSet(it, sets) }
        assertEquals(listOf("first", "first", "first", "second", "second"), found)
        assertTrue(recapTypeSet(2027, RECAP_TYPE_SETS) === types)
    }

    @Test
    fun everyLineGetsItsNumbers() {
        val expected =
            mapOf(
                "talker" to listOf(RecapNumber.Percent(44)),
                "time_traveler" to listOf(RecapNumber.Percent(75), RecapNumber.Year(2012)),
                "early_riser" to listOf(RecapNumber.Percent(42), RecapNumber.Hour(10)),
                "night_owl" to listOf(RecapNumber.Percent(42), RecapNumber.Hour(22)),
                "marathoner" to listOf(RecapNumber.Count(32)),
                "loyalist" to listOf(RecapNumber.Percent(65)),
                "explorer" to listOf(RecapNumber.Count(450), RecapNumber.Count(900)),
                "everyday" to listOf(RecapNumber.Count(356), RecapNumber.Count(356)),
            )
        for ((id, change) in pure) assertEquals(expected[id], listener(change).personality()?.first?.numbers, id)
        // Without history from before the year nobody can be called new.
        val explorer = assertNotNull(listener { artists = 900 }.personality()).first
        assertEquals("explorer", explorer.type.id)
        assertEquals(listOf<RecapNumber>(RecapNumber.Count(900)), explorer.numbers)
        assertEquals(1.0, explorer.score)
    }

    @Test
    fun releaseYearsCountOnlyWhenHalfTheMusicHasOne() {
        val listener = listener { old = 0.75 }
        val years = listener.years()
        val data = listener.data(range)
        assertNotNull(recapReadings(data, range, years)[RecapSignal.OLD_MUSIC_SHARE])
        assertNull(recapReadings(data, range, years.entries.take(45).associate { it.key to it.value })[RecapSignal.OLD_MUSIC_SHARE])
    }

    /** Artists known from Last.fm alone were not looked up, so they are not in the sentence either. */
    @Test
    fun newArtistsAreCountedAmongTheOnesThatWereLookedUp() {
        val all = listener { artists = 900 }.data(range)
        val data = RecapData(all.snapshot, finds = (1..200).map(::recapFind), artists = 400)
        val reading = recapReadings(data, range, emptyMap()).getValue(RecapSignal.NEW_ARTISTS_SHARE)
        assertEquals(0.5, reading.value)
        assertEquals(listOf<RecapNumber>(RecapNumber.Count(200), RecapNumber.Count(400)), reading.numbers)
    }
}
