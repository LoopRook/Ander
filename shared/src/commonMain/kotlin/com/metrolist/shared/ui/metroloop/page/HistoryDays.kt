/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the days of the History page in Mural and Slate: how many songs each holds, who was heard most, and where its songs
 * stand in the whole history. Pure, so it is checked without a database.
 */

package com.metrolist.shared.ui.metroloop.page

import com.metrolist.shared.model.HistoryDateBucket
import com.metrolist.shared.model.historyDateBucket
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** One song of the whole history, newest first: what the days count. */
data class HistoryMark(
    val artists: String,
    val playedAt: Long,
    val cover: String? = null,
)

/** Today, yesterday, this week, last week, or a month. */
data class HistoryDay(
    /** Stays the same while the page is open. */
    val key: String,
    val bucket: HistoryDateBucket,
    val count: Int,
    /** The first artist of more of its songs than anyone else's, where that is at least two songs. */
    val mostly: String?,
    /** Where its first song stands in the whole history, newest first. */
    val start: Int,
    /** When its newest song was played; names the month. */
    val newestAt: Long,
    /** The newest cover of the artist heard most, or simply the newest. */
    val cover: String? = null,
)

private val HistoryMark.firstArtist: String get() = artists.substringBefore(", ").trim()

/** Splits [marks] (newest first) into days. A day whose songs are not next to each other is kept as one. */
fun historyDays(
    marks: List<HistoryMark>,
    nowMs: Long,
    timeZone: TimeZone,
): List<HistoryDay> {
    val groups = LinkedHashMap<String, MutableList<Int>>()
    val buckets = mutableMapOf<String, HistoryDateBucket>()
    marks.forEachIndexed { index, mark ->
        val bucket = historyDateBucket(mark.playedAt, nowMs, timeZone)
        val key =
            if (bucket == HistoryDateBucket.MONTH) {
                val date = Instant.fromEpochMilliseconds(mark.playedAt).toLocalDateTime(timeZone).date
                "${date.year}-${date.month.number}"
            } else {
                bucket.name
            }
        buckets[key] = bucket
        groups.getOrPut(key) { mutableListOf() } += index
    }
    return groups.map { (key, places) ->
        val names = places.map { marks[it].firstArtist }.filter(String::isNotEmpty)
        val counts = names.groupingBy { it }.eachCount()
        val most = counts.maxByOrNull { it.value }
        val mostly = most?.takeIf { it.value >= 2 && counts.values.count { count -> count == it.value } == 1 }?.key
        HistoryDay(
            key = key,
            bucket = buckets.getValue(key),
            count = places.size,
            mostly = mostly,
            start = places.first(),
            newestAt = marks[places.first()].playedAt,
            cover =
                places.firstOrNull { mostly != null && marks[it].cover != null && marks[it].firstArtist == mostly }?.let { marks[it].cover }
                    ?: places.firstNotNullOfOrNull { marks[it].cover },
        )
    }
}
