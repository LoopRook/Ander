/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: what the recap's pages tell, read once from the statistics Metrolist's Wrapped has loaded, and saving its songs.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.Stable
import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlist.playlistMutation
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.wrapped.ListeningAgeData
import com.metrolist.shared.ui.wrapped.WrappedChapter
import com.metrolist.shared.ui.wrapped.longestStreak
import com.metrolist.shared.ui.wrapped.playedDays
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

@Stable
internal class RecapStory(
    val snapshot: HistoryStatisticsSnapshot,
    val range: StatisticsDateRange,
    val chapters: List<WrappedChapter>,
    val age: ListeningAgeData?,
) {
    val year: Int = range.start.year
    val songs = snapshot.songs
    val artists = snapshot.artists
    val albums = snapshot.albums
    val plays: Int = snapshot.totals.playCount
    val timeMs: Long = snapshot.totals.playTimeMs
    val amount: RecapAmount = recapAmount(timeMs, plays)
    val measuredPlays: Int = songs.sumOf { it.measuredPlayCount }
    val minutesADay: Long = timeMs / 60_000 / (range.start.daysUntil(range.end) + 1)

    /** Days with plays, oldest first, and how many plays each had. */
    val days: List<Pair<LocalDate, Int>> = snapshot.playedDays()
    val streak: Pair<LocalDate, LocalDate>? = longestStreak(days.map { it.first })
    val biggestDay: Pair<LocalDate, Int>? = days.maxByOrNull { it.second }
    val hours: IntArray = IntArray(24).also { counts -> snapshot.hourly.forEach { counts[it.bucket.toInt()] += it.playCount } }

    /** The lead song as something the player can play; null for one that is only known from Last.fm. */
    val leadSong: SongItem? = songs.firstOrNull()?.let { lead -> snapshot.songItems.firstOrNull { it.id == lead.songId } }

    private fun songCover(index: Int): String? = (songs.getOrNull(index) ?: songs.firstOrNull())?.thumbnailUrl

    fun artistCover(artist: HistoryArtistStatistic?): String? =
        artist?.thumbnailUrl ?: songs.firstOrNull { artist != null && it.artists.contains(artist.name) }?.thumbnailUrl

    /** The cover a page is built around; it also colors Mural's page. */
    fun cover(chapter: WrappedChapter): String? =
        when (chapter) {
            WrappedChapter.COVER, WrappedChapter.TRACKS -> songCover(0)
            WrappedChapter.TIME -> songCover(1)
            WrappedChapter.HOURS -> songCover(2)
            WrappedChapter.STREAK -> songCover(3)
            WrappedChapter.DAY -> songCover(4)
            WrappedChapter.LISTENING_AGE -> songCover(5)
            WrappedChapter.ARTISTS, WrappedChapter.SUMMARY -> artistCover(artists.firstOrNull()) ?: songCover(0)
            WrappedChapter.MIX -> artistCover(artists.getOrNull(1)) ?: songCover(1)
            WrappedChapter.ALBUMS -> albums.firstOrNull()?.thumbnailUrl ?: songCover(0)
        }

    /** The two small covers on the opening page: the next songs whose cover is not already on it. */
    fun openingCovers(): List<String> =
        songs
            .mapNotNull { it.thumbnailUrl }
            .distinct()
            .filter { it != songCover(0) }
            .take(2)
}

/** Saves [songIds], in their order, as a new playlist on this phone. All of it is saved or none. */
internal suspend fun saveRecapPlaylist(
    database: MusicDatabase,
    name: String,
    songIds: List<String>,
): Result<String> =
    playlistMutation {
        require(songIds.isNotEmpty())
        val playlist = PlaylistEntity(name = name, isLocal = true)
        database.withDatabaseTransaction {
            val dao = database.dao()
            dao.insert(playlist)
            songIds.forEachIndexed { index, id -> dao.insert(PlaylistSongMap(playlistId = playlist.id, songId = id, position = index)) }
        }
        playlist.id
    }
