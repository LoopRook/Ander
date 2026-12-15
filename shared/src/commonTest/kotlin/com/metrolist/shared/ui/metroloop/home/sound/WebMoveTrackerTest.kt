/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: the move tracker. Invented ids only.
 */

package com.metrolist.shared.ui.metroloop.home.sound

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebMoveTrackerTest {
    @Test
    fun aSecondTapDuringAMoveStartsAMoveOfItsOwn() {
        val t = WebMoveTracker()
        val first = t.begin("A")
        val second = t.begin("B")
        assertEquals("B", t.tapped.value)
        assertTrue(first != second)
    }

    @Test
    fun theAnswerOfAnOlderMoveIsIgnored() {
        val t = WebMoveTracker()
        val first = t.begin("A")
        val second = t.begin("B")
        assertFalse(t.finish(first))
        assertEquals("B", t.tapped.value)
        assertTrue(t.finish(second))
        assertNull(t.tapped.value)
    }

    @Test
    fun theWebArrivingForTheTappedArtistEndsTheWait() {
        val t = WebMoveTracker()
        t.begin("A")
        t.arrived("Z")
        assertEquals("A", t.tapped.value)
        t.arrived("A")
        assertNull(t.tapped.value)
    }

    @Test
    fun anOlderWebArrivingDoesNotEndALaterTapsWait() {
        val t = WebMoveTracker()
        t.begin("A")
        t.begin("B")
        t.arrived("A")
        assertEquals("B", t.tapped.value)
    }
}
