/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T164: the Your Mix card of the day, from plain facts and a date.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MixCardTest {
    private val day = LocalDate(2026, 12, 11)

    private fun artist(name: String) = KnownArtist("UC$name", name, "photo-$name", 9, 9, 0)

    private fun known(
        id: String,
        cover: String?,
        vararg by: String,
    ) = KnownSong(SongItem(id, "Song $id", cover, by.map { ArtistTiny("UC$it", it) }, null), setOf(id), 1, null, false, false)

    private fun saved(
        artists: List<KnownArtist>,
        date: LocalDate = day,
    ) = SavedPicks(date, "account", "language", leaders = artists)

    @Test
    fun theSameDayGivesTheSameCardWhateverTheOrderOfThePlays() {
        val artists = ('A'..'I').map { artist(it.toString()) }
        val songs = artists.flatMap { a -> (1..12).map { known("${a.name}$it", "cover-${a.name}$it", a.name) } }
        val facts = ListeningFacts(songs, artists, null)
        assertEquals(saved(artists).withMixCard(facts), saved(artists.reversed()).withMixCard(facts))

        val cards = (0 until 14).map { saved(artists, day.plus(it, DateTimeUnit.DAY)).withMixCard(facts).leaders }
        val shown = cards.map { card -> card.take(5).map { it.thumbnail } }
        val same = shown.zipWithNext { today, tomorrow -> tomorrow.count { it in today } }
        assertTrue(same.average() <= 1.0, "nearly every picture is new the next day: $same")
        assertTrue(shown.flatten().toSet().size >= 35, "two weeks have many pictures")
    }

    @Test
    fun anArtistWithoutACoverKeepsThePhoto() {
        val artists = listOf(artist("A"), artist("B"))
        val facts = ListeningFacts(listOf(known("a", "cover-a", "A"), known("b", null, "B")), artists, null)
        val card = saved(artists).withMixCard(facts)
        assertEquals(mapOf("UCA" to "cover-a", "UCB" to "photo-B"), card.leaders.associate { it.id to it.thumbnail })
        // A cover that turns up later the same day waits for tomorrow.
        val later = ListeningFacts(facts.songs + known("b2", "cover-b2", "B"), artists, null)
        assertEquals(card, card.withMixCard(later))
    }

    @Test
    fun aGuestSongAndASharedCoverComeLast() {
        val artists = listOf(artist("A"), artist("B"))
        val songs =
            listOf(known("own", "cover-own", "A")) + (1..20).map { known("guest$it", "cover-guest$it", "B", "A") }
        assertEquals("own", mixOpeners(artists.take(1), ListeningFacts(songs, artists, null), day).getValue("UCA").id)

        val shared =
            (1..9).flatMap { listOf(known("a$it", "split=w120", "A"), known("b$it", "split=w544", "B")) } + known("b10", "alone", "B")
        assertEquals("b10", mixOpeners(artists, ListeningFacts(shared, artists, null), day).getValue("UCB").id)
        val onlyShared = ListeningFacts(shared.dropLast(1), artists, null)
        assertEquals("split=w544", mixOpeners(artists, onlyShared, day).getValue("UCB").thumbnail)
    }

    @Test
    fun theMixOpensWithTheSongOnTheCard() {
        val leader = artist("A")
        val songs = (1..30).map { known("a$it", "cover-a$it", "A") }
        val facts = ListeningFacts(songs, listOf(leader), null)
        for (opener in listOf("a1", "a17", "a30")) {
            val mix = buildMix(leader, listOf(leader), facts, emptyList(), day, offline = false, openerId = opener)
            assertEquals(opener, mix.songs.first().id)
            assertEquals(15, mix.songs.size)
            assertEquals(
                15,
                mix.songs
                    .map { it.id }
                    .toSet()
                    .size,
            )
        }
    }
}
