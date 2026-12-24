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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    fun cover(chapter: WrappedChapter): String? {
        val place = recapSongPlace(chapter)
        return when {
            place != null -> songCover(place)
            chapter == WrappedChapter.MIX -> artistCover(artists.getOrNull(1)) ?: songCover(1)
            chapter == WrappedChapter.ALBUMS -> albums.firstOrNull()?.thumbnailUrl ?: songCover(0)
            else -> artistCover(artists.firstOrNull()) ?: songCover(0)
        }
    }

    /** The two small covers on the opening page: the next songs whose cover is not already on it. */
    fun openingCovers(): List<String> =
        songs
            .mapNotNull { it.thumbnailUrl }
            .distinct()
            .filter { it != songCover(0) }
            .take(2)
}

/** Which of the year's songs a page is built around, by its place in the ranking; null for a page about artists or albums. */
internal fun recapSongPlace(chapter: WrappedChapter): Int? =
    when (chapter) {
        WrappedChapter.COVER, WrappedChapter.TRACKS -> 0
        WrappedChapter.TIME -> 1
        WrappedChapter.HOURS -> 2
        WrappedChapter.STREAK -> 3
        WrappedChapter.DAY -> 4
        WrappedChapter.LISTENING_AGE -> 5
        WrappedChapter.ARTISTS, WrappedChapter.MIX, WrappedChapter.ALBUMS, WrappedChapter.SUMMARY -> null
    }

/**
 * Each page's song: the one whose cover the page shows. [picks] are Metrolist's, one for each of [chapters]; they stay for the
 * pages about artists and albums, and where the song is only known from Last.fm and cannot be played.
 */
internal fun recapChapterSongs(
    snapshot: HistoryStatisticsSnapshot,
    chapters: List<WrappedChapter>,
    picks: List<SongItem>,
): List<SongItem> =
    picks.mapIndexed { index, pick ->
        val shown = recapSongPlace(chapters[index])?.let { snapshot.songs.getOrNull(it) ?: snapshot.songs.firstOrNull() }
        snapshot.songItems.firstOrNull { it.id == shown?.songId } ?: pick
    }

/** The id of a [year]'s playlist. It is fixed, so a year is saved once, whatever the playlist is called by then. */
internal fun recapPlaylistId(year: Int): String = "LPANDERYEAR$year"

private suspend fun MusicDatabase.recapPlaylist(year: Int): PlaylistEntity? =
    recapPlaylistId(year).let { id -> dao().findPlaylistEntity(id, id) }

/** Whether [year]'s playlist is there. When that cannot be read the button stays; saving again makes no second playlist. */
internal suspend fun isRecapPlaylistSaved(
    database: MusicDatabase,
    year: Int,
): Boolean =
    try {
        database.recapPlaylist(year) != null
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

/** Saves the playlist to its end even when the screen, and this scope with it, is left right after the tap. */
internal fun CoroutineScope.launchRecapSave(
    database: MusicDatabase,
    year: Int,
    name: String,
    songIds: List<String>,
    done: (saved: Boolean) -> Unit,
) = launch(start = CoroutineStart.UNDISPATCHED) {
    done(withContext(NonCancellable) { saveRecapPlaylist(database, year, name, songIds) }.isSuccess)
}

/** Saves [songIds], in their order, as [year]'s playlist on this phone, all or none. One that is already there stays as it is. */
internal suspend fun saveRecapPlaylist(
    database: MusicDatabase,
    year: Int,
    name: String,
    songIds: List<String>,
): Result<String> =
    playlistMutation {
        require(songIds.isNotEmpty())
        val playlist = PlaylistEntity(id = recapPlaylistId(year), name = name, isLocal = true)
        database.withDatabaseTransaction {
            if (database.recapPlaylist(year) == null) {
                val dao = database.dao()
                dao.insert(playlist)
                songIds.forEachIndexed { index, id ->
                    dao.insert(PlaylistSongMap(playlistId = playlist.id, songId = id, position = index))
                }
            }
        }
        playlist.id
    }
