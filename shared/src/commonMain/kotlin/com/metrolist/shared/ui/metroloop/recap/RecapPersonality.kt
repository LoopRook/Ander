/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T139: the listening personality. A type is one entry in a year's set; one function scores and ranks any set. To rename, retune
 * or add a type, edit the set and its strings; only a type with a new kind of number needs code (RecapSignal).
 */

package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_line_early_riser
import com.metrolist.shared.generated.resources.metroloop_recap_line_everyday
import com.metrolist.shared.generated.resources.metroloop_recap_line_explorer
import com.metrolist.shared.generated.resources.metroloop_recap_line_explorer_all
import com.metrolist.shared.generated.resources.metroloop_recap_line_loyalist
import com.metrolist.shared.generated.resources.metroloop_recap_line_marathoner
import com.metrolist.shared.generated.resources.metroloop_recap_line_night_owl
import com.metrolist.shared.generated.resources.metroloop_recap_line_talker
import com.metrolist.shared.generated.resources.metroloop_recap_line_time_traveler
import com.metrolist.shared.generated.resources.metroloop_recap_type_early_riser
import com.metrolist.shared.generated.resources.metroloop_recap_type_everyday
import com.metrolist.shared.generated.resources.metroloop_recap_type_explorer
import com.metrolist.shared.generated.resources.metroloop_recap_type_loyalist
import com.metrolist.shared.generated.resources.metroloop_recap_type_marathoner
import com.metrolist.shared.generated.resources.metroloop_recap_type_night_owl
import com.metrolist.shared.generated.resources.metroloop_recap_type_talker
import com.metrolist.shared.generated.resources.metroloop_recap_type_time_traveler
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.wrapped.playedDays
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

/** What a type is measured by. Shares run from 0 to 1. */
internal enum class RecapSignal {
    PODCAST_SHARE,
    OLD_MUSIC_SHARE,
    MORNING_SHARE,
    NIGHT_SHARE,
    LONG_SESSION_SHARE,
    TOP_ARTISTS_SHARE,
    NEW_ARTISTS_SHARE,

    /** Different artists in every 100 plays. */
    ARTISTS_PER_100_PLAYS,
    DAYS_SHARE,
}

/** A number in a type's line; the page writes it the way the phone writes numbers. */
internal sealed interface RecapNumber {
    data class Percent(
        val value: Int,
    ) : RecapNumber

    data class Count(
        val value: Long,
    ) : RecapNumber

    data class Year(
        val value: Int,
    ) : RecapNumber

    data class Hour(
        val value: Int,
    ) : RecapNumber
}

/** What a signal measured, and the numbers its line tells, in the order the line takes them. */
internal class RecapReading(
    val value: Double,
    val numbers: List<RecapNumber>,
)

/** One sentence. A plural goes by the first number. */
internal sealed interface RecapLine {
    class Plain(
        val text: StringResource,
    ) : RecapLine

    class Counted(
        val text: PluralStringResource,
    ) : RecapLine
}

/** The score is 0 at [starts], 1 at [full], and a straight line between. */
internal class RecapMeasure(
    val signal: RecapSignal,
    val starts: Double,
    val full: Double,
    val line: RecapLine,
) {
    fun score(value: Double): Double = ((value - starts) / (full - starts)).coerceIn(0.0, 1.0)
}

/** A type's score is the average of the [measures] that have enough data. */
internal class RecapType(
    val id: String,
    val name: StringResource,
    val measures: List<RecapMeasure>,
)

/** On a tie the earlier type wins, so the rarest come first. */
private val TYPES_2026 =
    listOf(
        type(
            "talker",
            Res.string.metroloop_recap_type_talker,
            RecapMeasure(RecapSignal.PODCAST_SHARE, 0.1, 0.5, RecapLine.Plain(Res.string.metroloop_recap_line_talker)),
        ),
        type(
            "time_traveler",
            Res.string.metroloop_recap_type_time_traveler,
            RecapMeasure(RecapSignal.OLD_MUSIC_SHARE, 0.3, 0.8, RecapLine.Plain(Res.string.metroloop_recap_line_time_traveler)),
        ),
        type(
            "early_riser",
            Res.string.metroloop_recap_type_early_riser,
            RecapMeasure(RecapSignal.MORNING_SHARE, 0.15, 0.45, RecapLine.Plain(Res.string.metroloop_recap_line_early_riser)),
        ),
        type(
            "night_owl",
            Res.string.metroloop_recap_type_night_owl,
            RecapMeasure(RecapSignal.NIGHT_SHARE, 0.15, 0.45, RecapLine.Plain(Res.string.metroloop_recap_line_night_owl)),
        ),
        type(
            "marathoner",
            Res.string.metroloop_recap_type_marathoner,
            RecapMeasure(RecapSignal.LONG_SESSION_SHARE, 0.2, 0.7, RecapLine.Counted(Res.plurals.metroloop_recap_line_marathoner)),
        ),
        type(
            "loyalist",
            Res.string.metroloop_recap_type_loyalist,
            RecapMeasure(RecapSignal.TOP_ARTISTS_SHARE, 0.25, 0.7, RecapLine.Plain(Res.string.metroloop_recap_line_loyalist)),
        ),
        type(
            "explorer",
            Res.string.metroloop_recap_type_explorer,
            RecapMeasure(RecapSignal.NEW_ARTISTS_SHARE, 0.1, 0.5, RecapLine.Counted(Res.plurals.metroloop_recap_line_explorer)),
            RecapMeasure(RecapSignal.ARTISTS_PER_100_PLAYS, 10.0, 40.0, RecapLine.Counted(Res.plurals.metroloop_recap_line_explorer_all)),
        ),
        type(
            "everyday",
            Res.string.metroloop_recap_type_everyday,
            RecapMeasure(RecapSignal.DAYS_SHARE, 0.6, 0.98, RecapLine.Plain(Res.string.metroloop_recap_line_everyday)),
        ),
    )

private fun type(
    id: String,
    name: StringResource,
    vararg measures: RecapMeasure,
) = RecapType(id, name, measures.toList())

/** The sets by the year they came in. An old year keeps its own when a new one is added. */
internal val RECAP_TYPE_SETS: Map<Int, List<RecapType>> = mapOf(2026 to TYPES_2026)

/** The set of [year], or the latest one before it. */
internal fun <T> recapTypeSet(
    year: Int,
    sets: Map<Int, T>,
): T = sets.getValue(sets.keys.filter { it <= year }.maxOrNull() ?: sets.keys.min())

/** One type as the page shows it, with the sentence that explains it. */
internal class RecapTrait(
    val type: RecapType,
    val score: Double,
    val line: RecapLine,
    val numbers: List<RecapNumber>,
)

internal class RecapPersonality(
    val first: RecapTrait,
    /** Null when only the first stands out. */
    val second: RecapTrait?,
)

internal const val FIRST_FROM = 0.25
internal const val SECOND_FROM = 0.5

/** Ranks [types] by what was measured; null when nothing stands out. */
internal fun recapPersonality(
    readings: Map<RecapSignal, RecapReading>,
    types: List<RecapType>,
): RecapPersonality? {
    // The sort keeps the set's own order between equal scores.
    val ranked = types.mapNotNull { traitOf(it, readings) }.sortedByDescending { it.score }
    val first = ranked.firstOrNull()?.takeIf { it.score >= FIRST_FROM } ?: return null
    return RecapPersonality(first, ranked.getOrNull(1)?.takeIf { it.score >= SECOND_FROM })
}

internal fun traitOf(
    type: RecapType,
    readings: Map<RecapSignal, RecapReading>,
): RecapTrait? {
    val measured = type.measures.mapNotNull { measure -> readings[measure.signal]?.let { measure to it } }
    if (measured.isEmpty()) return null
    val scores = measured.map { (measure, reading) -> measure.score(reading.value) }
    // The line tells what made the score: the first measure that added to it.
    val (measure, reading) = measured[scores.indexOfFirst { it > 0.0 }.coerceAtLeast(0)]
    return RecapTrait(type, scores.average(), measure.line, reading.numbers)
}

// ---- measuring ----

private const val HOUR_MS = 3_600_000L
private const val LEAST_LISTENING_MS = 5 * HOUR_MS
private const val LEAST_PLAYS = 50

/** A share of the music says little about someone who hardly plays any beside their podcasts. */
private const val LEAST_MUSIC_MS = HOUR_MS
private const val LEAST_PLAYS_FOR_VARIETY = 100
private const val LEAST_DAYS = 60
private const val LONG_SESSION_MS = 2 * HOUR_MS
private const val TOP_ARTISTS = 5
private const val OLD_AFTER_YEARS = 14
private const val MORNING_FROM = 5
private const val MORNING_UNTIL = 10
private const val NIGHT_FROM = 22
private const val NIGHT_UNTIL = 4

private fun percent(share: Double) = RecapNumber.Percent((share * 100).roundToInt())

/** What [data] measures of each signal; one without enough data is left out, and all of them for a year with little in it. */
internal fun recapReadings(
    data: RecapData,
    range: StatisticsDateRange,
    /** Release years, by song id, as far as they are known. */
    songYears: Map<String, Int>,
): Map<RecapSignal, RecapReading> {
    val snapshot = data.snapshot
    val musicMs = snapshot.totals.playTimeMs
    val podcastMs = data.podcasts?.timeMs ?: 0L
    val musicPlays = snapshot.totals.playCount
    if (musicMs + podcastMs < LEAST_LISTENING_MS || musicPlays + (data.podcasts?.plays ?: 0) < LEAST_PLAYS) return emptyMap()
    return buildMap {
        val podcastShare = podcastMs.toDouble() / (musicMs + podcastMs)
        put(RecapSignal.PODCAST_SHARE, RecapReading(podcastShare, listOf(percent(podcastShare))))
        if (musicMs >= LEAST_MUSIC_MS) {
            oldMusic(data, range.start.year - OLD_AFTER_YEARS, songYears)?.let { put(RecapSignal.OLD_MUSIC_SHARE, it) }
            hours(data, MORNING_UNTIL) { it in MORNING_FROM until MORNING_UNTIL }?.let { put(RecapSignal.MORNING_SHARE, it) }
            hours(data, NIGHT_FROM) { it >= NIGHT_FROM || it < NIGHT_UNTIL }?.let { put(RecapSignal.NIGHT_SHARE, it) }
            val inSessions = data.sessions.sumOf { it.playTimeMs }
            if (inSessions >= LEAST_MUSIC_MS) {
                val long = data.sessions.filter { it.playTimeMs >= LONG_SESSION_MS }
                val share = long.sumOf { it.playTimeMs }.toDouble() / inSessions
                put(RecapSignal.LONG_SESSION_SHARE, RecapReading(share, listOf(RecapNumber.Count(long.size.toLong()))))
            }
            // With five artists or fewer the share is all of it and says nothing.
            if (snapshot.artists.size > TOP_ARTISTS) {
                val share = topArtistsMs(data).toDouble() / musicMs
                put(RecapSignal.TOP_ARTISTS_SHARE, RecapReading(share, listOf(percent(share))))
            }
        }
        val artists = snapshot.artists.size
        if (musicPlays >= LEAST_PLAYS_FOR_VARIETY && artists > 0) {
            data.finds?.let { finds ->
                val numbers = listOf(RecapNumber.Count(finds.size.toLong()), RecapNumber.Count(artists.toLong()))
                put(RecapSignal.NEW_ARTISTS_SHARE, RecapReading(finds.size.toDouble() / artists, numbers))
            }
            val variety = artists * 100.0 / musicPlays
            put(RecapSignal.ARTISTS_PER_100_PLAYS, RecapReading(variety, listOf(RecapNumber.Count(artists.toLong()))))
        }
        val played = snapshot.playedDays()
        val days = played.firstOrNull()?.let { it.first.daysUntil(range.end) + 1 } ?: 0
        if (days >= LEAST_DAYS) {
            val numbers = listOf(RecapNumber.Count(played.size.toLong()), RecapNumber.Count(days.toLong()))
            put(RecapSignal.DAYS_SHARE, RecapReading(played.size.toDouble() / days, numbers))
        }
    }
}

/** Music from before the year [before], out of the music whose year is known; null when that is less than half of it. */
private fun oldMusic(
    data: RecapData,
    before: Int,
    songYears: Map<String, Int>,
): RecapReading? {
    val dated = data.snapshot.songs.filter { it.songId in songYears }
    val datedMs = dated.sumOf { it.playTimeMs }
    if (datedMs * 2 < data.snapshot.totals.playTimeMs) return null
    val share = dated.filter { songYears.getValue(it.songId) < before }.sumOf { it.playTimeMs }.toDouble() / datedMs
    return RecapReading(share, listOf(percent(share), RecapNumber.Year(before)))
}

private fun hours(
    data: RecapData,
    told: Int,
    counts: (hour: Int) -> Boolean,
): RecapReading? {
    val all = data.hourSeconds.sum()
    if (all * 1000 < LEAST_MUSIC_MS) return null
    val counted = data.hourSeconds.filterIndexed { hour, _ -> counts(hour) }
    val share = counted.sum().toDouble() / all
    return RecapReading(share, listOf(percent(share), RecapNumber.Hour(told)))
}

/** The time of the songs by any of the five most heard artists. A song by two of them counts once. */
private fun topArtistsMs(data: RecapData): Long {
    val top =
        data.snapshot.artists
            .take(TOP_ARTISTS)
            .map { it.name.trim().lowercase() }
    return data.snapshot.songs
        .filter { song ->
            val credit = ", ${song.artists.trim().lowercase()}, "
            top.any { ", $it, " in credit }
        }.sumOf { it.playTimeMs }
}
