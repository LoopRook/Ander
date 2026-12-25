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
import com.metrolist.shared.db.entities.withoutHistoryArtistPlaceholder
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlist.playlistMutation
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.wrapped.ListeningAgeData
import com.metrolist.shared.ui.wrapped.WrappedChapter
import com.metrolist.shared.ui.wrapped.longestStreak
import com.metrolist.shared.ui.wrapped.playedDays
import com.metrolist.shared.ui.wrapped.wrappedChapterSongs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** The pages in their order. T139: Ander's own list, so Metrolist's Wrapped keeps its own. */
internal enum class RecapChapter {
    COVER,
    TIME,
    HOURS,
    TRACKS,
    MONTHS,
    STREAK,
    ARTISTS,
    MIX,
    FINDS,
    DAY,
    ALBUMS,
    PODCASTS,
    LISTENING_AGE,
    PERSONALITY,
    SUMMARY,
}

@Stable
internal class RecapStory(
    val data: RecapData,
    val range: StatisticsDateRange,
    val age: ListeningAgeData?,
    val personality: RecapPersonality? = null,
    val chapters: List<RecapChapter> = recapChapters(data, age, personality),
) {
    val snapshot: HistoryStatisticsSnapshot = data.snapshot
    val year: Int = range.start.year
    val wholeYear: Boolean = range.tellsWholeYear()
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

    val months = data.months

    /** The month with the most listening time. */
    val fullestMonth: RecapMonth? = months.maxWithOrNull(compareBy<RecapMonth> { it.timeMs }.thenBy { it.plays })
    val finds = data.finds.orEmpty()
    val podcasts = data.podcasts

    private fun songCover(index: Int): String? = (songs.getOrNull(index) ?: songs.firstOrNull())?.thumbnailUrl

    fun artistCover(artist: HistoryArtistStatistic?): String? =
        artist?.thumbnailUrl ?: songs.firstOrNull { artist != null && it.artists.contains(artist.name) }?.thumbnailUrl

    /** The cover a page is built around; it also colors Mural's page. */
    fun cover(chapter: RecapChapter): String? {
        val place = recapSongPlace(chapter)
        return when {
            place != null -> songCover(place)
            chapter == RecapChapter.MONTHS -> fullestMonth?.song?.thumbnailUrl ?: songCover(0)
            chapter == RecapChapter.MIX -> artistCover(artists.getOrNull(1)) ?: songCover(1)
            chapter == RecapChapter.FINDS -> artistCover(finds.firstOrNull()?.artist) ?: songCover(0)
            chapter == RecapChapter.ALBUMS -> albums.firstOrNull()?.thumbnailUrl ?: songCover(0)
            chapter == RecapChapter.PODCASTS -> podcasts?.shows?.firstOrNull()?.thumbnailUrl ?: songCover(0)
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

/** Which of the year's songs a page is built around, by its place in the ranking; null for a page about something else. */
internal fun recapSongPlace(chapter: RecapChapter): Int? =
    when (chapter) {
        RecapChapter.COVER, RecapChapter.TRACKS -> 0

        RecapChapter.TIME -> 1

        RecapChapter.HOURS -> 2

        RecapChapter.STREAK -> 3

        RecapChapter.DAY -> 4

        RecapChapter.LISTENING_AGE -> 5

        RecapChapter.PERSONALITY -> 6

        RecapChapter.MONTHS, RecapChapter.ARTISTS, RecapChapter.MIX, RecapChapter.FINDS, RecapChapter.ALBUMS, RecapChapter.PODCASTS,
        RecapChapter.SUMMARY,
        -> null
    }

/**
 * Each page's song: the one whose cover the page shows, or one by the artist or from the album it shows. Where that song is only
 * known from Last.fm and cannot be played, another of the year's songs plays. An artist's page takes the artist's next song when
 * their first one was just heard, as the top song or on the page before ([songBy]). An episode never does: on the podcasts' page the
 * song of the page before goes on. Empty when there is nothing to play.
 */
internal fun recapChapterSongs(story: RecapStory): List<SongItem> {
    val snapshot = story.snapshot
    val byId = snapshot.songItems.associateBy { it.id }
    val playable = story.songs.mapNotNull { byId[it.songId] }.ifEmpty { snapshot.songItems }
    val top = playable.firstOrNull() ?: return emptyList()
    val album = wrappedChapterSongs(snapshot, listOf(WrappedChapter.ALBUMS)).firstOrNull()
    val songs = mutableListOf<SongItem>()
    for (chapter in story.chapters) {
        val place = recapSongPlace(chapter)
        val before = songs.lastOrNull()?.id
        val topSong = songs.getOrNull(story.chapters.indexOf(RecapChapter.TRACKS))?.id
        songs +=
            when {
                place != null -> byId[(story.songs.getOrNull(place) ?: story.songs.firstOrNull())?.songId] ?: playable.getOrNull(place)
                chapter == RecapChapter.MONTHS -> story.fullestMonth?.let { byId[it.song.songId] }
                chapter == RecapChapter.ARTISTS -> story.data.songBy(story.artists.firstOrNull(), before, topSong)
                chapter == RecapChapter.MIX -> story.data.songBy(story.artists.getOrNull(1), before, topSong)
                chapter == RecapChapter.FINDS -> story.data.songBy(story.finds.firstOrNull()?.artist, before, topSong)
                chapter == RecapChapter.ALBUMS -> album
                chapter == RecapChapter.PODCASTS -> songs.lastOrNull()
                else -> top
            } ?: top
    }
    return songs
}

/**
 * T145: the song an artist's page plays: the most heard one of their own that is not the page before's nor the year's top song. When
 * those are all there is, the top song plays, or the page before's goes on. A song they are only a guest on sounds like somebody
 * else's, so it is taken when they have none of their own; one that YouTube took down only when there is no other.
 */
private fun RecapData.songBy(
    artist: HistoryArtistStatistic?,
    before: String?,
    topSong: String?,
): SongItem? {
    if (artist == null) return null
    // `songItems` are in the order of the year's ranking, and the first of the best wins.
    val theirs = snapshot.songItems.filter { song -> credits(song).any { it.isOf(artist) } }
    // Two artists can share a name, so it decides alone only where the id leads nowhere.
    return theirs
        .ifEmpty { snapshot.songItems.filter { song -> credits(song).any { it.name.isSameName(artist.name) } } }
        .minByOrNull { song ->
            // By name: YouTube gives some artists two ids, and a song can have both.
            val leads = listOfNotNull(song.artists.firstOrNull(), credits[song.id]?.firstOrNull()?.let { ArtistTiny(it.id, it.name) })
            val own = credits(song).any { credit -> credit.isOf(artist) && leads.any { it.name.isSameName(credit.name) } }
            val repeats =
                when (song.id) {
                    before -> 2
                    topSong -> 1
                    else -> 0
                }
            (if (song.isUnavailable) 6 else 0) + (if (own) 0 else 3) + repeats
        }
}

/**
 * A song's artists with every id they are known by. The song itself is not enough: it has no id for an artist that is stored as
 * local, nor for one that its last play names differently ("A, B" in one piece), and the statistics rank the artist by that id.
 */
private fun RecapData.credits(song: SongItem): List<ArtistTiny> {
    val stored = credits[song.id].orEmpty().map { ArtistTiny(it.id.realArtistId(), it.name) }
    val shown = song.artists.map { it.copy(id = it.id.realArtistId()) }
    // A name without an id would match everyone who is called that; the library may know who it is.
    return stored + shown.filter { artist -> artist.id != null || stored.none { it.id != null && it.name.isSameName(artist.name) } }
}

/** Null for an id that only stands in for a name, as in the statistics. */
private fun String?.realArtistId(): String? = withoutHistoryArtistPlaceholder()?.takeUnless { it.startsWith("LA") }

private fun ArtistTiny.isOf(artist: HistoryArtistStatistic): Boolean =
    if (artist.id != null && id != null) id == artist.id else name.isSameName(artist.name)

private fun String.isSameName(other: String): Boolean = trim().equals(other.trim(), ignoreCase = true)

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
