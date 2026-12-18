/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85/T103: the web's tap that waits for the player service right after the app opens.
 */

package com.metrolist.android.playback.sample

import com.metrolist.android.playback.LatestRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestRequestTest {
    private val ran = ArrayList<String>()
    private val waiting = LatestRequest()

    @Test
    fun onlyTheLastTapRunsAndOnlyOnce() {
        waiting.set { ran += "first" }
        waiting.set { ran += "second" }
        assertTrue(waiting.pending)
        waiting.run()
        assertFalse(waiting.pending)
        waiting.run()
        assertEquals(listOf("second"), ran)
    }

    @Test
    fun aTapThatWaitsForTheServiceStillRunsWhenTheServiceConnects() {
        // T103: the first tap after a cold start may wait longer than a few seconds for the service; it must still run.
        waiting.set { ran += "clip" }
        waiting.run()
        waiting.set { ran += "full" }
        waiting.run()
        assertEquals(listOf("clip", "full"), ran)
    }

    @Test
    fun leavingBeforeThePlayerIsThereCancelsIt() {
        waiting.set { ran += "clip" }
        waiting.clear()
        waiting.run()
        assertEquals(emptyList<String>(), ran)
        assertFalse(waiting.pending)
    }
}
