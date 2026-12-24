/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T139: the numbers behind the listening personality, for tuning its types on a real history. Debug builds only, and only counts and
 * scores: the log never gets a song, an artist or a show.
 *
 * Open the recap, then: adb logcat -d -s RecapTuning
 */

package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.db.HistoryPlay
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.withHistoryStatExclusions
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Instant

private const val TAG = "RecapTuning"

/** Does nothing at all in a release build. */
internal suspend fun MusicDatabase.logRecapTuning(
    data: RecapData,
    range: StatisticsDateRange,
    songYears: Map<String, Int>,
) {
    if (BuildConfig.DEBUG) YtLogger.d(TAG, recapTuning(data, range, songYears).joinToString("\n"))
}

internal suspend fun MusicDatabase.recapTuning(
    data: RecapData,
    range: StatisticsDateRange,
    songYears: Map<String, Int>,
): List<String> {
    val (since, until) = range.epochRange()
    val history = withHistoryStatExclusions(untilMs = until) { oldestMusic(until) to oldestMusic(since - 1) }
    return recapTuning(data, range, songYears, history.first, history.second)
}

private fun recapTuning(
    data: RecapData,
    range: StatisticsDateRange,
    songYears: Map<String, Int>,
    history: HistoryPlay?,
    before: HistoryPlay?,
): List<String> {
    val readings = recapReadings(data, range, songYears)
    val types = recapTypeSet(range.start.year, RECAP_TYPE_SETS)
    val personality = recapPersonality(readings, types)
    val totals = data.snapshot.totals
    val songs = data.snapshot.songs
    return buildList {
        add("---- ${range.start} to ${range.end}")
        val start = history?.takeIf { it.playTime > 0 }?.let { Instant.fromEpochMilliseconds(it.timestamp) }
        add("history starts ${start?.toLocalDateTime(TimeZone.currentSystemDefault())?.date ?: "never"}")
        val new = data.finds?.size ?: "history too short"
        add("music plays before the year: ${before?.playTime ?: 0}, new artists: $new of ${data.artists}")
        add("music: ${totals.playCount} plays, ${hours(totals.playTimeMs)} hours, ${data.snapshot.artists.size} artists")
        add("podcasts: ${data.podcasts?.plays ?: 0} plays, ${hours(data.podcasts?.timeMs ?: 0)} hours")
        add("songs with a release year: ${songs.count { it.songId in songYears }} of ${songs.size}")
        for ((type, score) in types.map { it to traitOf(it, readings)?.score }.sortedByDescending { it.second ?: -1.0 }) {
            val measures =
                type.measures.joinToString { measure ->
                    val value = readings[measure.signal]?.value
                    val measured = value?.let { "${rounded(it)} scores ${rounded(measure.score(it))}" } ?: "not enough data"
                    "${measure.signal} $measured (0 at ${measure.starts}, 1 at ${measure.full})"
                }
            add("${type.id}: ${score?.let(::rounded) ?: "none"} = $measures")
        }
        add("shown first (from $FIRST_FROM): ${personality?.first?.type?.id ?: "none"}")
        add("shown second (from $SECOND_FROM): ${personality?.second?.type?.id ?: "none"}")
    }
}

private fun hours(ms: Long): Double = (ms / 360_000.0).roundToInt() / 10.0

private fun rounded(value: Double): Double = (value * 1000).roundToInt() / 1000.0
