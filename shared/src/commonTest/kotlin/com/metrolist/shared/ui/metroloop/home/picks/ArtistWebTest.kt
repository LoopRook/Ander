/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T46: the artist web and its sample, from plain facts and the artists YouTube gave.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtistWebTest {
    @Test
    fun theWebStartChangesDailyAmongTheTopFive() {
        val artists =
            (1..20).map { rank ->
                KnownArtist("UC$rank", "Artist $rank", null, plays90 = rank, songsPlayed90 = rank / 3, likedSongs = 0)
            } + KnownArtist("", "No page", null, plays90 = 50, songsPlayed90 = 9, likedSongs = 0)
        val facts = ListeningFacts(emptyList(), artists, null)
        val top = setOf("UC20", "UC19", "UC18", "UC17", "UC16")
        val dates = (1..31).map { LocalDate(2026, 12, it) }
        val days = dates.map { webStartCandidates(facts, it).map { artist -> artist.id } }
        val leading = dates.map { leaderOfTheDay(mixLeaders(facts), it)?.id }
        assertEquals(top, days.map { it.first() }.toSet(), "the days start at each of the top five")
        days.zipWithNext { today, tomorrow -> assertTrue(today[0] != tomorrow[0], "never the same start two days running") }
        // A failed page falls back to the leader who would be next, unless the mix has one of them that day.
        days.indices
            .filter { it + 1 < days.size && leading[it] !in top && leading[it + 1] !in top }
            .also {
                assertTrue(
                    it.isNotEmpty(),
                )
            }.forEach {
                assertEquals(days[it][1], days[it + 1][0])
            }
        days.forEach { assertEquals(3, it.toSet().size) }

        val two = ListeningFacts(emptyList(), artists.take(2), null)
        val first = webStartCandidates(two, LocalDate(2026, 12, 10)).map { it.id }
        assertEquals(first.reversed(), webStartCandidates(two, LocalDate(2026, 12, 11)).map { it.id })
        assertEquals(emptyList(), webStartCandidates(ListeningFacts(emptyList(), emptyList(), null), LocalDate(2026, 12, 10)))
    }

    @Test
    fun theWebNeverStartsAtTheDaysMixLeader() {
        // With a single leader both can only be that artist.
        for (count in 2..12) {
            val artists = (1..count).map { KnownArtist("UC$it", "Artist $it", null, plays90 = it + 3, songsPlayed90 = 1, likedSongs = 0) }
            val facts = ListeningFacts(emptyList(), artists, null)
            for (offset in 0L..60L) {
                val day = LocalDate.fromEpochDays(LocalDate(2026, 12, 1).toEpochDays() + offset)
                assertTrue(
                    webStartCandidates(facts, day).first() != leaderOfTheDay(mixLeaders(facts), day),
                    "$count leaders on $day",
                )
            }
        }
    }

    @Test
    fun atMostOneFavouriteAround() {
        val favourites =
            listOf(
                KnownArtist("UCF1", "Favourite 1", null, plays90 = 12, songsPlayed90 = 5, likedSongs = 0),
                KnownArtist("UCF2", "Favourite 2", null, plays90 = 10, songsPlayed90 = 4, likedSongs = 0),
                KnownArtist("UCF3", "Favourite 3", null, plays90 = 8, songsPlayed90 = 3, likedSongs = 0),
            )
        val facts = ListeningFacts(emptyList(), favourites, null)
        val favouriteIds = favourites.mapTo(HashSet()) { it.id }
        val centre = artist("UCC", "Centre")
        val similar = (1..20).map { artist("UCS$it", "Similar $it") }.toMutableList()
        similar[0] = artist("UCF2", "Favourite 2")
        similar[9] = artist("UCF1", "Favourite 1")
        similar[15] = artist("UCF3", "Favourite 3")

        // The first favourite in YouTube's order is kept and the other two are skipped.
        val stop = webStop(centre, similar, facts, emptyList())
        assertEquals(5, stop.around.size)
        assertEquals(1, stop.around.count { it.id in favouriteIds })
        assertEquals(
            listOf("UCF2", "UCS2", "UCS3", "UCS4", "UCS5"),
            stop.around.map { it.id },
        )

        // A branch that is nothing but favourites still shows one rather than five.
        val onlyFavourites = (1..6).map { KnownArtist("UCO$it", "Only $it", null, 9, 3, 0) }
        val onlyShelf = onlyFavourites.map { artist(it.id, it.name) }
        val onlyStop = webStop(centre, onlyShelf, ListeningFacts(emptyList(), onlyFavourites, null), emptyList())
        assertEquals(1, onlyStop.around.size)
    }

    @Test
    fun visitedArtistsComeLastButStayReachable() {
        val facts = ListeningFacts(emptyList(), emptyList(), null)
        val centre = artist("UCC", "Centre")
        val similar =
            listOf(artist("UCC", "Centre"), artist("", "No id")) +
                (1..20).map { artist("UCS$it", "Similar $it") }

        // Nothing visited yet: the first five of YouTube's order, without the centre or the nameless entry.
        assertEquals(
            listOf("UCS1", "UCS2", "UCS3", "UCS4", "UCS5"),
            webStop(centre, similar, facts, emptyList()).around.map { it.id },
        )

        // A few visited: they move behind the rest instead of leaving a hole.
        val few = listOf("UCS2", "UCS5", "UCS7")
        assertEquals(
            listOf("UCS1", "UCS3", "UCS4", "UCS6", "UCS8"),
            webStop(centre, similar, facts, few).around.map { it.id },
        )

        // Almost all visited: the last unvisited ones come first, then the visited fill the rest.
        val many = (1..20).map { "UCS$it" }.filterNot { it == "UCS3" || it == "UCS7" }
        assertEquals(
            listOf("UCS3", "UCS7", "UCS1", "UCS2", "UCS4"),
            webStop(centre, similar, facts, many).around.map { it.id },
        )

        // Every one visited, as after a long session: five are still there to move to.
        val all = (1..20).map { "UCS$it" }
        val last = webStop(centre, similar, facts, all)
        assertEquals(5, last.around.size)
        assertEquals(listOf("UCS1", "UCS2", "UCS3", "UCS4", "UCS5"), last.around.map { it.id })
    }

    @Test
    fun thirtyStopsNeverRunOutOfCovers() {
        val favourites =
            listOf(
                KnownArtist("UCS3", "Similar 3", null, plays90 = 9, songsPlayed90 = 4, likedSongs = 0),
                KnownArtist("UCS12", "Similar 12", null, plays90 = 7, songsPlayed90 = 3, likedSongs = 0),
                KnownArtist("UCS18", "Similar 18", null, plays90 = 5, songsPlayed90 = 2, likedSongs = 0),
            )
        val facts = ListeningFacts(emptyList(), favourites, null)
        val favouriteIds = favourites.mapTo(HashSet()) { it.id }
        val similar = (1..20).map { artist("UCS$it", "Similar $it") }
        var centre = artist("UCstart", "Start")
        val visited = ArrayList<String>()
        val offered = LinkedHashSet<String>()

        repeat(30) { stopNumber ->
            val stop = webStop(centre, similar, facts, visited)
            assertEquals(5, stop.around.size, "stop $stopNumber")
            assertTrue(stop.around.none { it.id == centre.id }, "the centre came back at stop $stopNumber")
            val ids = stop.around.map { it.id }
            assertEquals(5, ids.distinct().size, "a cover repeated at stop $stopNumber")
            assertTrue(stop.around.count { it.id in favouriteIds } <= 1, "too many favourites at stop $stopNumber")
            visited += centre.id
            centre = stop.around.first()
            offered += stop.around.map { it.id }
        }
        assertEquals(20, offered.size)
    }

    @Test
    fun mostPlayedIsOnlyTheArtistTheOwnerReallyPlaysMost() {
        val facts =
            ListeningFacts(
                emptyList(),
                listOf(
                    KnownArtist("UCA", "A", null, plays90 = 12, songsPlayed90 = 5, likedSongs = 0),
                    KnownArtist("UCB", "B", null, plays90 = 4, songsPlayed90 = 2, likedSongs = 0),
                ),
                null,
            )
        val similar = listOf(artist("UCS1", "Similar"))
        assertTrue(webStop(artist("UCA", "A"), similar, facts, emptyList()).mostPlayed)
        assertFalse(webStop(artist("UCB", "B"), similar, facts, emptyList()).mostPlayed)

        // A phone with no plays starts at a liked artist; that is not "you play them most".
        val liked =
            ListeningFacts(
                emptyList(),
                listOf(KnownArtist("UCC", "C", null, plays90 = 0, songsPlayed90 = 0, likedSongs = 5)),
                null,
            )
        assertFalse(webStop(artist("UCC", "C"), similar, liked, emptyList()).mostPlayed)

        // A stop reached by moving is never the first stop.
        assertFalse(webStop(artist("UCA", "A"), similar, facts, listOf("UCS1")).mostPlayed)
    }

    @Test
    fun sampleIsTheMostPopularUnknownSong() {
        val facts =
            ListeningFacts(
                songs = (1..30).map { known(track("k$it", "Song $it"), plays = 3) },
                artists = emptyList(),
                coveredSince = null,
            )
        val popular =
            (1..30).map { track("k$it", "Song $it") } +
                (31..50).map { track("u$it", "Song $it") }

        // The first 30 are known by ID, so the first of the 20 new ones is the sample.
        assertEquals("u31", sampleOf(popular, facts, 15)?.song?.id)

        // The same song under a video ID is known too, and a nameless or unavailable entry is never played.
        val audio = track("audio", "Known", duration = 200)
        val knownAudio = ListeningFacts(listOf(known(audio)), emptyList(), null)
        val mixed =
            listOf(
                track("", "No id"),
                track("gone", "Unavailable").copy(isUnavailable = true),
                track("video", "Known (Official Video)", duration = 200),
                track("fresh", "Fresh", duration = 200),
            )
        assertEquals("fresh", sampleOf(mixed, knownAudio, 15)?.song?.id)

        // They know every song: the first one is the sample.
        assertEquals("audio", sampleOf(listOf(audio), knownAudio, 15)?.song?.id)
    }

    @Test
    fun sampleStartsAThirdInAndFits() {
        val facts = ListeningFacts(emptyList(), emptyList(), null)

        fun sample(duration: Long?): Sample? = sampleOf(listOf(track("s", "Song", duration)), facts, 15)

        assertEquals(60_000L, sample(180)?.startMs)
        assertEquals(15_000L, sample(180)?.lengthMs)
        assertEquals(3_000L, sample(18)?.startMs)
        assertEquals(15_000L, sample(18)?.lengthMs)
        assertEquals(0L, sample(10)?.startMs)
        assertEquals(10_000L, sample(10)?.lengthMs)
        assertEquals(30_000L, sample(null)?.startMs)
        assertEquals(15_000L, sample(null)?.lengthMs)

        // A 10 second sample on an 18 second song still fits from a third in: 6 seconds.
        val ten = sampleOf(listOf(track("s", "Song", 18)), facts, 10)
        assertEquals(6_000L, ten?.startMs)
        assertEquals(10_000L, ten?.lengthMs)
    }

    @Test
    fun sampleOfSkipsASongAnotherArtistJustSampledWhenThisArtistHasAnother() {
        val facts = ListeningFacts(emptyList(), emptyList(), null)
        val shared = track("shared", "Shared Hit", 200)
        val own = track("own", "Own Song", 200)
        assertEquals("shared", sampleOf(listOf(shared, own), facts, 15)?.song?.id)
        assertEquals("own", sampleOf(listOf(shared, own), facts, 15, setOf("shared"))?.song?.id)
        assertEquals("shared", sampleOf(listOf(shared), facts, 15, setOf("shared"))?.song?.id, "falls back when it is the only song")
    }

    @Test
    fun noSongsNoSample() {
        val facts = ListeningFacts(emptyList(), emptyList(), null)
        assertNull(sampleOf(emptyList(), facts, 15))
        assertNull(sampleOf(listOf(track("gone", "Gone").copy(isUnavailable = true)), facts, 15))
        assertNull(sampleOf(listOf(track("", "No id")), facts, 15))
    }

    private fun artist(
        id: String,
        name: String,
    ): ArtistItem = ArtistItem(id, name, null)

    private fun track(
        id: String,
        title: String,
        duration: Long? = null,
    ): SongItem = SongItem(id, title, null, listOf(ArtistTiny("UCA", "A")), null, duration = duration)
}
