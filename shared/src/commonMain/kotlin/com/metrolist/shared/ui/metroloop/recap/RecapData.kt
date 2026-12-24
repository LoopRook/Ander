/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T139: the year's numbers that only Ander's recap needs, on top of Wrapped's: podcasts apart from the music, the months, the
 * artists that are new, and how the year was listened to.
 */

package com.metrolist.shared.ui.metroloop.recap

import com.metrolist.shared.api.lastfm.LastFmListen
import com.metrolist.shared.db.HistoryArtistCredit
import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryKind
import com.metrolist.shared.db.HistoryPlay
import com.metrolist.shared.db.HistorySession
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.PRECISE_TIME_FILTER
import com.metrolist.shared.db.artistMetadata
import com.metrolist.shared.db.artistStatistics
import com.metrolist.shared.db.credits
import com.metrolist.shared.db.historyStatsQuery
import com.metrolist.shared.db.listeningSessions
import com.metrolist.shared.db.playedLocalTime
import com.metrolist.shared.db.statGroups
import com.metrolist.shared.db.withHistoryStatExclusions
import com.metrolist.shared.db.wrappedStatisticsSnapshot
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** A month with music: its song with the most listening time, and how much music there was in all. */
internal class RecapMonth(
    val month: Month,
    val song: HistoryStatGroup,
    val timeMs: Long,
    val plays: Int,
)

/** An artist heard for the first time this year. */
internal class RecapFind(
    val artist: HistoryArtistStatistic,
    val since: Month,
)

internal class RecapShow(
    val name: String,
    val thumbnailUrl: String?,
    val timeMs: Long,
    val episodes: Int,
)

internal class RecapPodcasts(
    /** The most listening time first; never empty. */
    val shows: List<RecapShow>,
    /** The one episode with the most listening time, and its show. */
    val episode: HistoryStatGroup,
    val episodeShow: String,
    val timeMs: Long,
    val plays: Int,
)

/** Everything the recap tells. [snapshot] is Wrapped's own statistics, of the music alone. */
internal class RecapData(
    val snapshot: HistoryStatisticsSnapshot,
    /** In the order of the year; a month without music is left out. */
    val months: List<RecapMonth> = emptyList(),
    /** The most listening time first; null when the history does not go back far enough to tell who is new. */
    val finds: List<RecapFind>? = null,
    /** Null without any, or while podcasts are hidden. */
    val podcasts: RecapPodcasts? = null,
    /** Seconds of music in each hour of the day. */
    val hourSeconds: List<Long> = List(24) { 0L },
    val sessions: List<HistorySession> = emptyList(),
)

/** Reads the year from [sinceMs] to [untilMs]. */
internal suspend fun MusicDatabase.recapData(
    sinceMs: Long,
    untilMs: Long,
    lastFm: List<LastFmListen> = emptyList(),
): RecapData =
    withContext(Dispatchers.Default) {
        // The widest period first: what is blocked is worked out once and then holds for every shorter one.
        val before = withHistoryStatExclusions(untilMs = untilMs) { artistsBefore(sinceMs) }
        // A followed show has a picture of its own.
        val pictures = dao().subscribedPodcasts().first().associate { it.id to it.thumbnailUrl }
        val snapshot = wrappedStatisticsSnapshot(sinceMs, untilMs, lastFm, HistoryKind.MUSIC)
        withHistoryStatExclusions(sinceMs, untilMs) {
            // One row for a song and a day, so each belongs to one month. Songs known from Last.fm alone are not in here.
            val days = statGroups(sinceMs, untilMs, catalogArtistIds = true, groupByDay = true, kind = HistoryKind.MUSIC)
            RecapData(
                snapshot = snapshot,
                months = recapMonths(days),
                finds = before?.let { recapFinds(days, artistMetadata(days), it) },
                podcasts = if (Settings.shared.hidePodcasts) null else recapPodcasts(sinceMs, untilMs, pictures),
                hourSeconds = hourSeconds(sinceMs, untilMs),
                sessions = listeningSessions(sinceMs, untilMs, catalogArtistIds = true, kind = HistoryKind.MUSIC),
            )
        }
    }

private fun HistoryStatGroup.month(): Month =
    Instant.fromEpochMilliseconds(lastPlayedAt).toLocalDateTime(TimeZone.currentSystemDefault()).month

/** Listening time decides; plays do where no time is known. */
private val MostHeard = compareByDescending<HistoryStatGroup> { it.playTimeMs }.thenByDescending { it.playCount }

/** [groups] of the same song or episode as one. */
private fun List<HistoryStatGroup>.together(): List<HistoryStatGroup> =
    groupBy { it.songId }
        .values
        .map { plays ->
            val byDate = plays.sortedByDescending { it.lastPlayedAt }
            byDate.first().copy(
                thumbnailUrl = byDate.firstNotNullOfOrNull { it.thumbnailUrl },
                playCount = plays.sumOf { it.playCount },
                playTimeMs = plays.sumOf { it.playTimeMs },
                measuredPlayCount = plays.sumOf { it.measuredPlayCount },
            )
        }.sortedWith(MostHeard)

private fun recapMonths(days: List<HistoryStatGroup>): List<RecapMonth> =
    days
        .groupBy { it.month() }
        .entries
        .sortedBy { it.key }
        .map { (month, plays) ->
            RecapMonth(month, plays.together().first(), plays.sumOf { it.playTimeMs }, plays.sumOf { it.playCount })
        }

/** Who was heard before the year, by id and by name: an old play may know only the name. */
private class HeardBefore(
    val ids: Set<String>,
    val names: Set<String>,
)

/** Plays must reach this far back before the year, and be this many, or everyone would look new. */
private const val HISTORY_DAYS = 90
private const val HISTORY_PLAYS = 50
private const val DAY_MS = 86_400_000L

/** YouTube may date a play only to a month. */
private const val LOOSE_DATE_MS = 31 * DAY_MS

/** The date of the oldest music play until [untilMs] (0 without any), and in `playTime` how many plays there are. */
internal suspend fun MusicDatabase.oldestMusic(untilMs: Long): HistoryPlay? =
    dao()
        .historyPlays(
            historyStatsQuery(
                "SELECT COALESCE(MIN(CASE WHEN e.remoteDateLabel IS NULL THEN e.timestamp ELSE e.timestamp + $LOOSE_DATE_MS END), 0) " +
                    "AS timestamp, COUNT(*) AS playTime",
                Long.MIN_VALUE,
                untilMs,
                catalogArtistIds = true,
                kind = HistoryKind.MUSIC,
            ),
        ).firstOrNull()

private suspend fun MusicDatabase.artistsBefore(sinceMs: Long): HeardBefore? {
    val until = sinceMs - 1
    val oldest = oldestMusic(until) ?: return null
    if (oldest.playTime < HISTORY_PLAYS || oldest.timestamp > sinceMs - HISTORY_DAYS * DAY_MS) return null
    val groups = statGroups(Long.MIN_VALUE, until, catalogArtistIds = true, kind = HistoryKind.MUSIC)
    val metadata = artistMetadata(groups).groupBy { it.songId }
    val credits = groups.flatMap { it.credits(metadata) }
    // Without its own list of names a play has them in one text: "A, B" was both A and B.
    val texts = groups.map { it.artists }.distinct()
    return HeardBefore(
        credits.mapTo(HashSet()) { it.id },
        (credits.map { it.name } + texts + texts.flatMap { it.split(',', '&') }).mapTo(HashSet(), ::nameKey),
    )
}

private fun nameKey(name: String): String = name.trim().lowercase()

private fun recapFinds(
    days: List<HistoryStatGroup>,
    metadata: List<HistoryArtistCredit>,
    before: HeardBefore,
): List<RecapFind> {
    val bySong = metadata.groupBy { it.songId }
    val since = HashMap<String, Month>()
    for (group in days) {
        val month = group.month()
        for (credit in group.credits(bySong)) {
            val key = nameKey(credit.name)
            since[key] = minOf(since[key] ?: month, month)
        }
    }
    return artistStatistics(days, metadata)
        .filter { it.name.isNotBlank() && it.id !in before.ids && nameKey(it.name) !in before.names }
        .sortedByDescending { it.playTimeMs }
        .distinctBy { nameKey(it.name) }
        .map { RecapFind(it, since.getValue(nameKey(it.name))) }
}

private suspend fun MusicDatabase.recapPodcasts(
    sinceMs: Long,
    untilMs: Long,
    pictures: Map<String, String?>,
): RecapPodcasts? {
    val blocked = BlockedContent.snapshot()
    val episodes =
        statGroups(sinceMs, untilMs, catalogArtistIds = true, kind = HistoryKind.PODCASTS)
            .filterNot { blocked.isArtistBlocked(ArtistTiny(it.albumId, it.album.orEmpty())) }
    // A play may have kept no show; the episode's other plays and the library know it.
    val library = dao().getSongsByIds(episodes.map { it.songId }.distinct()).associateBy { it.song.id }
    val shows =
        episodes
            .groupBy { library[it.songId]?.song?.albumId ?: it.albumId.orEmpty() }
            .mapNotNull { (id, plays) ->
                val name =
                    plays.sortedByDescending { it.lastPlayedAt }.firstNotNullOfOrNull { play -> play.album?.takeIf { it.isNotBlank() } }
                        ?: plays.firstNotNullOfOrNull { play -> library[play.songId]?.song?.albumName?.takeIf { it.isNotBlank() } }
                        ?: return@mapNotNull null
                val heard = plays.together()
                val picture = pictures[id] ?: heard.firstNotNullOfOrNull { it.thumbnailUrl }
                RecapShow(name, picture, heard.sumOf { it.playTimeMs }, heard.size) to heard
            }.sortedByDescending { it.first.timeMs }
    if (shows.isEmpty()) return null
    val (show, episode) = shows.map { (show, heard) -> show to heard.first() }.maxBy { it.second.playTimeMs }
    return RecapPodcasts(
        shows.map { it.first },
        episode,
        show.name,
        shows.sumOf { it.first.timeMs },
        shows.sumOf { (_, heard) -> heard.sumOf { it.playCount } },
    )
}

private suspend fun MusicDatabase.hourSeconds(
    sinceMs: Long,
    untilMs: Long,
): List<Long> {
    val seconds = LongArray(24)
    dao()
        .historyStatBuckets(
            historyStatsQuery(
                "SELECT ${playedLocalTime("%H")} AS bucket, SUM(e.playTime) / 1000 AS playCount",
                sinceMs,
                untilMs,
                catalogArtistIds = true,
                suffix = "$PRECISE_TIME_FILTER AND e.playTimeKnown = 1 AND e.playTime > 0 GROUP BY bucket",
                kind = HistoryKind.MUSIC,
            ),
        ).forEach { seconds[it.bucket.toInt()] += it.playCount.toLong() }
    return seconds.toList()
}
