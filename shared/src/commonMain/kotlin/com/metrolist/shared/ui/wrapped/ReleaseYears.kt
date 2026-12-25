/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T148: the release years behind the listening age. The lookup is Metrolist's own, from WrappedScreen.kt, in two halves: what the
 * phone knows, which Ander's recap reads before it opens, and what has to come from YouTube.
 */

package com.metrolist.shared.ui.wrapped

import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

/** Release years by song and album id, the album of each song without a year, and the albums whose year only YouTube knows. */
internal class ReleaseYears(
    val songs: Map<String, Int> = emptyMap(),
    val albums: Map<String, Int> = emptyMap(),
    val songAlbums: Map<String, String> = emptyMap(),
    val unknownAlbums: List<String> = emptyList(),
)

private const val MOST_FETCHED = 15

/** The years that are on the phone. */
internal suspend fun MusicDatabase.localReleaseYears(
    snapshot: HistoryStatisticsSnapshot,
    wrappedYear: Int,
): ReleaseYears {
    if (snapshot.songs.isEmpty() && snapshot.albums.isEmpty()) return ReleaseYears()
    val resolvedSongs = LinkedHashMap<String, Int>()
    val resolvedAlbums = LinkedHashMap<String, Int>()
    val resolvedSongAlbums = LinkedHashMap<String, String>()
    val localSongs =
        try {
            dao().getSongsByIds(snapshot.songs.map { it.songId }).associateBy { it.id }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            emptyMap()
        }

    for (song in localSongs.values) {
        val album = song.album ?: continue
        album.year.validReleaseYear(wrappedYear)?.let { resolvedAlbums[album.id] = it }
    }

    val candidateAlbumIds = LinkedHashSet<String>()
    val fallbackAlbumIds = LinkedHashSet<String>()
    for (entry in snapshot.songs) {
        val song = localSongs[entry.songId]
        val year = song?.song?.year.validReleaseYear(wrappedYear) ?: song?.album?.year.validReleaseYear(wrappedYear)
        if (year != null) {
            resolvedSongs[entry.songId] = year
        } else {
            val preferredAlbumId = entry.albumId ?: song?.album?.id
            val albumId = preferredAlbumId ?: song?.song?.albumId
            if (!albumId.isNullOrBlank()) {
                resolvedSongAlbums[entry.songId] = albumId
                if (albumId !in resolvedAlbums) {
                    if (preferredAlbumId != null) candidateAlbumIds.add(albumId) else fallbackAlbumIds.add(albumId)
                }
            }
        }
    }
    for (album in snapshot.albums) {
        val albumId = album.id?.takeIf { it.isNotBlank() } ?: continue
        if (albumId !in resolvedAlbums) candidateAlbumIds.add(albumId)
    }
    candidateAlbumIds.addAll(fallbackAlbumIds)

    if (candidateAlbumIds.isNotEmpty()) {
        val fetchedLocalAlbums =
            try {
                candidateAlbumIds.chunked(500).flatMap { dao().albumEntitiesByIds(it) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                emptyList()
            }
        for (album in fetchedLocalAlbums) {
            album.year.validReleaseYear(wrappedYear)?.let { resolvedAlbums[album.id] = it }
        }
    }
    addSongYears(resolvedSongs, resolvedAlbums, resolvedSongAlbums)
    return ReleaseYears(
        resolvedSongs,
        resolvedAlbums,
        resolvedSongAlbums,
        candidateAlbumIds.filter { it !in resolvedAlbums && isFetchableAlbumId(it) },
    )
}

/** With the years that YouTube tells of the first few [ReleaseYears.unknownAlbums]. They are asked for once. */
internal suspend fun ReleaseYears.withFetched(wrappedYear: Int): ReleaseYears {
    val resolvedAlbums = LinkedHashMap(albums)
    val resolvedSongs = LinkedHashMap(songs)
    withTimeoutOrNull(10_000L) {
        coroutineScope {
            val fetched =
                unknownAlbums
                    .take(MOST_FETCHED)
                    .map { albumId ->
                        async {
                            val year =
                                try {
                                    withTimeoutOrNull(4_000L) {
                                        GlobalYouTubeRepository.instance.getAlbumYear(albumId).validReleaseYear(wrappedYear)
                                    }
                                } catch (_: CancellationException) {
                                    currentCoroutineContext().ensureActive()
                                    null
                                } catch (_: Exception) {
                                    null
                                }
                            if (year != null) albumId to year else null
                        }
                    }.awaitAll()
                    .filterNotNull()
            for ((id, year) in fetched) resolvedAlbums[id] = year
        }
    }
    addSongYears(resolvedSongs, resolvedAlbums, songAlbums)
    return ReleaseYears(resolvedSongs, resolvedAlbums, songAlbums)
}

private fun addSongYears(
    songs: MutableMap<String, Int>,
    albums: Map<String, Int>,
    songAlbums: Map<String, String>,
) {
    for ((songId, albumId) in songAlbums) {
        if (songId !in songs) albums[albumId]?.let { songs[songId] = it }
    }
}
