/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: the trail model. Invented artists only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class WebTrailTest {
    private fun artist(
        n: Int,
        liked: Boolean = false,
        picture: String? = "pic$n",
    ) = TrailArtist("UC$n", "Artist $n", picture, liked)

    private fun WebTrail.ids() = artists.map { it.id }

    @Test
    fun anEmptyTrailHasNoCurrentArtist() {
        val trail = WebTrail()
        assertEquals(emptyList(), trail.artists)
        assertNull(trail.current)
    }

    @Test
    fun artistsAreKeptOldestFirstAndTheLastVisitedIsCurrent() {
        val trail = WebTrail().visit(artist(1)).visit(artist(2)).visit(artist(3))
        assertEquals(listOf("UC1", "UC2", "UC3"), trail.ids())
        assertEquals("UC3", trail.currentId)
        assertEquals(artist(3), trail.current)
    }

    @Test
    fun goingBackMovesNothingAndOnlyMarksTheCurrentArtist() {
        val trail =
            WebTrail()
                .visit(artist(1))
                .visit(artist(2))
                .visit(artist(3))
                .visit(artist(1))
        assertEquals(listOf("UC1", "UC2", "UC3"), trail.ids())
        assertEquals("UC1", trail.currentId)
    }

    @Test
    fun visitingTheCurrentArtistAgainChangesNothing() {
        val trail = WebTrail().visit(artist(1)).visit(artist(2))
        assertEquals(trail, trail.visit(artist(2)))
    }

    @Test
    fun aRevisitKeepsWhatIsKnownButFillsAMissingPicture() {
        val first = WebTrail().visit(artist(1, liked = true, picture = null)).visit(artist(2))
        val again = first.visit(artist(1, liked = false, picture = "late"))
        assertEquals(TrailArtist("UC1", "Artist 1", "late", liked = true), again.artists[0])
        val kept = again.visit(artist(1, picture = "other"))
        assertEquals("late", kept.artists[0].pictureUrl)
    }

    @Test
    fun theTrailHoldsAtMostTwentyAndDropsTheOldest() {
        var trail = WebTrail()
        for (n in 1..25) trail = trail.visit(artist(n))
        assertEquals(WEB_TRAIL_LIMIT, trail.artists.size)
        assertEquals("UC6", trail.artists.first().id)
        assertEquals("UC25", trail.artists.last().id)
        assertEquals("UC25", trail.currentId)
    }

    @Test
    fun goingBackToTheOldestDropsNothing() {
        var trail = WebTrail()
        for (n in 1..WEB_TRAIL_LIMIT) trail = trail.visit(artist(n))
        trail = trail.visit(artist(1))
        assertEquals(WEB_TRAIL_LIMIT, trail.artists.size)
        assertEquals("UC1", trail.artists.first().id)
        assertEquals("UC1", trail.currentId)
    }

    @Test
    fun anArtistDroppedFromTheTrailCanComeBackAsNew() {
        var trail = WebTrail()
        for (n in 1..21) trail = trail.visit(artist(n))
        assertEquals("UC2", trail.artists.first().id)
        trail = trail.visit(artist(1))
        assertEquals("UC1", trail.artists.last().id)
        assertEquals("UC3", trail.artists.first().id)
    }

    @Test
    fun likingMarksOneArtistAndLeavesTheOrder() {
        val trail =
            WebTrail()
                .visit(artist(1))
                .visit(artist(2))
                .visit(artist(3))
                .withLiked("UC2", true)
        assertEquals(listOf(false, true, false), trail.artists.map { it.liked })
        assertEquals(listOf("UC1", "UC2", "UC3"), trail.ids())
        assertEquals("UC3", trail.currentId)
        assertEquals(false, trail.withLiked("UC2", false).artists[1].liked)
    }

    @Test
    fun likingAnArtistNotOnTheTrailChangesNothing() {
        val trail = WebTrail().visit(artist(1))
        assertSame(trail, trail.withLiked("UC9", true))
        assertSame(trail, trail.withLiked("UC1", false))
    }
}
