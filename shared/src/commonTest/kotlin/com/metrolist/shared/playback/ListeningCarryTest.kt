package com.metrolist.shared.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** T87: the owner's song keeps its earlier listening time and "already counted" mark when a Full song hands the queue back. */
class ListeningCarryTest {
    @Test
    fun aSongWithNoCarryRequestedStartsFresh() {
        val carry = ListeningCarry()
        carry.finished("a", 40_000L, counted = true)
        assertNull(carry.takeFor("a"))
    }

    @Test
    fun theReturnedSongContinuesItsEarlierSessionOnce() {
        val carry = ListeningCarry()
        carry.finished("a", 40_000L, counted = true)
        carry.carryOver("a")
        assertEquals(ListeningCarry.Finished(40_000L, true), carry.takeFor("a"))
        assertNull(carry.takeFor("a"), "used once")
    }

    @Test
    fun anotherSongStartingFirstCancelsTheCarry() {
        val carry = ListeningCarry()
        carry.finished("a", 40_000L, counted = false)
        carry.carryOver("a")
        assertNull(carry.takeFor("b"))
        assertNull(carry.takeFor("a"))
    }

    @Test
    fun theFullSongsOwnSessionDoesNotReplaceTheOwnersSong() {
        val carry = ListeningCarry()
        carry.finished("a", 40_000L, counted = true)
        carry.finished("full", 200_000L, counted = true)
        carry.carryOver("a")
        assertEquals(40_000L, carry.takeFor("a")!!.playedMs)
    }

    @Test
    fun aFullSongOfTheSameSongDoesNotReplaceTheOwnersSession() {
        val carry = ListeningCarry()
        carry.setAside("a")
        carry.finished("a", 90_000L, counted = true)
        assertNull(carry.takeFor("a"), "the Full song starts fresh")
        carry.finished("a", 20_000L, counted = false)
        carry.carryOver("a")
        assertEquals(ListeningCarry.Finished(90_000L, true), carry.takeFor("a"))
    }

    @Test
    fun aNewFullSongForgetsTheSessionSetAsideBefore() {
        val carry = ListeningCarry()
        carry.setAside("a")
        carry.finished("a", 90_000L, counted = true)
        carry.setAside("b")
        carry.finished("b", 10_000L, counted = false)
        carry.carryOver("b")
        assertEquals(10_000L, carry.takeFor("b")!!.playedMs)
        carry.carryOver("a")
        assertNull(carry.takeFor("a"))
    }

    @Test
    fun onlyTheLatestFewSongsAreRemembered() {
        val carry = ListeningCarry(keep = 2)
        carry.finished("a", 1L, true)
        carry.finished("b", 2L, true)
        carry.finished("c", 3L, true)
        carry.carryOver("a")
        assertNull(carry.takeFor("a"))
    }
}
