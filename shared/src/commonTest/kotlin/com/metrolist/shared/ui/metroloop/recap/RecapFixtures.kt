// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.db.HistoryAlbumStatistic
import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryBucket
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.HistoryTotals
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.Month

internal const val HOUR = 3_600_000L

internal fun recapSong(
    n: Int,
    timeMs: Long = 200_000L,
    plays: Int = 5,
) = HistoryStatGroup("s$n", "Song $n", "Artist $n", null, "Album $n", "b$n", "cover$n", true, plays, timeMs, 0, 0, 200)

/** An invented year. Song n is by artist n, on album n, and has its own cover. */
internal fun recapYear(
    songs: Int = 8,
    unplayable: Int? = null,
    timeMs: Long = 200_000L * songs,
): HistoryStatisticsSnapshot =
    HistoryStatisticsSnapshot(
        (1..songs).map { recapSong(it) },
        (1..songs).map { HistoryArtistStatistic("Artist $it", 5, 200_000L, "face$it", "a$it") },
        (1..songs).map { HistoryAlbumStatistic("Album $it", "Artist $it", "cover$it", 5, 200_000L, "b$it") },
        HistoryTotals(5 * songs, timeMs),
        listOf(HistoryBucket("2026-03-01", 18), HistoryBucket("2026-03-02", 22)),
        listOf(HistoryBucket("09", 18), HistoryBucket("20", 22)),
        songItems =
            (1..songs).filter { it != unplayable }.map {
                SongItem("s$it", "Song $it", "cover$it", listOf(ArtistTiny("a$it", "Artist $it")), AlbumTiny("b$it", "Album $it"))
            },
    )

internal fun recapFind(n: Int) = RecapFind(HistoryArtistStatistic("Artist $n", 5, 200_000L, "face$n", "a$n"), Month.MARCH)

internal fun recapPodcastYear(
    shows: Int = 3,
    timeMs: Long = 21 * HOUR,
) = RecapPodcasts(
    (1..shows).map { RecapShow("Show $it", "show$it", timeMs / shows, 9) },
    recapSong(90, 2 * HOUR, 1).copy(songId = "e1", title = "Episode 1", thumbnailUrl = "episode1"),
    "Show 1",
    timeMs,
    9 * shows,
)

/** A year with something on every page. June's song is song 7, and artist 4 is the find that was heard most. */
internal fun fullRecapYear(snapshot: HistoryStatisticsSnapshot = recapYear()): RecapData =
    RecapData(
        snapshot,
        months =
            listOf(Month.JANUARY, Month.FEBRUARY, Month.JUNE).mapIndexed { index, month ->
                RecapMonth(month, recapSong(index + 5), (index + 1) * HOUR, 9)
            },
        finds = (4..8).map(::recapFind),
        podcasts = recapPodcastYear(),
    )

/** Night Owl with a bit of Explorer. */
internal fun recapNightOwl(): RecapPersonality? =
    recapPersonality(
        mapOf(
            RecapSignal.NIGHT_SHARE to RecapReading(0.4, listOf(RecapNumber.Percent(40), RecapNumber.Hour(22))),
            RecapSignal.NEW_ARTISTS_SHARE to RecapReading(0.35, listOf(RecapNumber.Count(210), RecapNumber.Count(612))),
        ),
        recapTypeSet(2026, RECAP_TYPE_SETS),
    )
