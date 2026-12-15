/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * Your Mix for someone new: until an artist has been played or liked enough to lead, the mix is YouTube's own list. Both
 * styles then show covers from that list where the artists' covers go. A tapped cover takes the lead like an artist's does,
 * and play starts the list at the leading cover's song.
 */

package com.metrolist.shared.ui.metroloop.home

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist

/**
 * The songs whose covers stand in for the leaders, at most [limit]; empty as soon as there is a leader. Every artist has one
 * before any has two, and songs without a picture come last.
 */
fun mixStarterSongs(
    state: HomePicksState,
    limit: Int,
): List<SongItem> {
    if (state.leaders.isNotEmpty()) return emptyList()
    val songs =
        state.mix
            ?.songs
            .orEmpty()
            .distinctBy { it.id }
    val (pictured, plain) = songs.partition { !it.thumbnail.isNullOrBlank() }
    val firsts = pictured.distinctBy { it.starterName() }
    val firstIds = firsts.mapTo(HashSet()) { it.id }
    return (firsts + pictured.filter { it.id !in firstIds } + plain).take(limit)
}

/** Where play starts in [songs]: at the leading cover's song, or at the top when an artist leads. */
fun mixStartIndex(
    songs: List<SongItem>,
    leadId: String?,
): Int = songs.indexOfFirst { it.id == leadId }.coerceAtLeast(0)

/** The name shown for a song's cover: its artist, or its title when it has none. */
fun SongItem.starterName(): String = artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: title

/** The song as a cover of the part. The id is the song's, so it never matches an artist's. */
fun SongItem.starterCover(): KnownArtist =
    KnownArtist(id = id, name = starterName(), thumbnail = thumbnail, plays90 = 0, songsPlayed90 = 0, likedSongs = 0)
