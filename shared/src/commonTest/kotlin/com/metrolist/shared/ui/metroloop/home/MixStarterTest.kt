/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * The covers Your Mix shows before any artist can lead it.
 */

package com.metrolist.shared.ui.metroloop.home

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.KnownArtist
import com.metrolist.shared.ui.metroloop.home.picks.YourMix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MixStarterTest {
    private fun song(
        id: String,
        artist: String?,
        picture: String? = "https://example.invalid/$id",
    ) = SongItem(
        id = id,
        title = "Song $id",
        thumbnail = picture,
        artists = listOfNotNull(artist?.let { ArtistTiny(name = it, id = "UC$it") }),
        album = null,
    )

    private fun state(
        vararg songs: SongItem,
        leaders: List<KnownArtist> = emptyList(),
    ) = HomePicksState(
        leaders = leaders,
        mix = YourMix(leaderId = "UCa", songs = songs.toList(), newIds = songs.mapTo(HashSet()) { it.id }),
        mixSettled = true,
    )

    @Test
    fun someoneNewSeesOneCoverPerArtistFirst() {
        val state = state(song("1", "a"), song("2", "a"), song("3", "b"), song("4", "c"), song("5", "b"))
        assertEquals(listOf("1", "3", "4"), mixStarterSongs(state, 3).map { it.id })
        assertEquals(listOf("1", "3", "4", "2", "5"), mixStarterSongs(state, 9).map { it.id })
    }

    @Test
    fun aMixThatIsAPartAlwaysHasACoverToDraw() {
        val state = state(song("1", null, picture = null))
        assertTrue(mixIsAPart(state))
        assertEquals(listOf("Song 1"), mixStarterSongs(state, 5).map { it.starterCover().name })
    }

    @Test
    fun aMixWithNothingToDrawIsNotAPart() = assertEquals(false, mixIsAPart(state()))

    @Test
    fun playStartsAtTheLeadingCoversSong() {
        val songs = listOf(song("1", "a"), song("2", "b"), song("3", "c"))
        assertEquals(2, mixStartIndex(songs, "3"))
        assertEquals(0, mixStartIndex(songs, "UCa"))
        assertEquals(0, mixStartIndex(songs, null))
    }

    @Test
    fun songsWithoutAPictureComeLast() {
        val state = state(song("1", "a", picture = null), song("2", "b"), song("3", "b"))
        assertEquals(listOf("2", "3", "1"), mixStarterSongs(state, 5).map { it.id })
    }

    @Test
    fun aRepeatedSongIsOneCover() {
        assertEquals(listOf("1"), mixStarterSongs(state(song("1", "a"), song("1", "a")), 5).map { it.id })
    }

    @Test
    fun theArtistsTakeOverAsSoonAsOneCanLead() {
        val leader = KnownArtist("UCz", "z", null, plays90 = 3, songsPlayed90 = 1, likedSongs = 0)
        assertEquals(emptyList(), mixStarterSongs(state(song("1", "a"), leaders = listOf(leader)), 5))
    }
}
