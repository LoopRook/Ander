/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T85: the web's tap that waits for the player service right after the app opens.
 */

package com.metrolist.android.playback.sample

import com.metrolist.android.playback.LatestRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class LatestRequestTest {
    private var now = 0L
    private val ran = ArrayList<String>()
    private val waiting = LatestRequest { now }

    @Test
    fun onlyTheLastTapRunsAndOnlyOnce() {
        waiting.set(8_000) { ran += "first" }
        waiting.set(8_000) { ran += "second" }
        waiting.run()
        waiting.run()
        assertEquals(listOf("second"), ran)
    }

    @Test
    fun aClipThatWaitedTooLongIsDroppedButAFullSongIsNot() {
        waiting.set(8_000) { ran += "clip" }
        now = 8_001
        waiting.run()
        waiting.set(Long.MAX_VALUE) { ran += "full" }
        now = 60_000
        waiting.run()
        assertEquals(listOf("full"), ran)
    }

    @Test
    fun leavingBeforeThePlayerIsThereCancelsIt() {
        waiting.set(8_000) { ran += "clip" }
        waiting.clear()
        waiting.run()
        assertEquals(emptyList<String>(), ran)
    }
}
