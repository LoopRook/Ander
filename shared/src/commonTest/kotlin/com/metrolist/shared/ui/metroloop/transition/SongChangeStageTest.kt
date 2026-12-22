// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.metrolist.shared.ui.metroloop.immersive.scrimTone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** T129: which song each of the background's two panes shows while the artwork leads a song change. */
class SongChangeStageTest {
    private class Change(
        override var outgoingUrl: String?,
        override var incomingUrl: String?,
        override var progress: Float = 0f,
    ) : StagedChange {
        override val look: SongChangeLook = SongChangeLook.Crossfade
        override val direction: Int = 1
    }

    private fun SongChangeStage.urls(rest: String) = List(2) { pane -> goalOf(pane) { rest }?.url }

    @Test
    fun aFinishedChangeLeavesTheNewSongOnScreenAndTheNextOneRunsBack() {
        val stage = SongChangeStage()
        assertEquals(listOf("a", null), stage.urls("a"))
        val first = Change("a", "b")
        stage.begin(first)
        // The page may already know the new cover; the old song's pane must not.
        assertEquals(listOf<String?>("a", "b"), stage.urls("b"))
        first.progress = 1f
        stage.end(first)
        assertNull(stage.change)
        assertEquals(listOf(null, "b"), stage.urls("b"))
        stage.begin(Change("b", "c"))
        assertEquals(listOf<String?>("c", "b"), stage.urls("c"))
    }

    @Test
    fun aChangeCutShortEarlyKeepsTheOldPaneSoItsColoursFadeOn() {
        val stage = SongChangeStage()
        val change = Change("a", "b", progress = 0.3f)
        stage.begin(change)
        stage.end(change)
        assertEquals(listOf("b", null), stage.urls("b"))
        assertFalse(stage.stillHidden(0), "the pane on screen fades, it never jumps")
    }

    @Test
    fun aSkipPastHalfwayStartsFromThePaneThatWasComingIn() {
        val stage = SongChangeStage()
        stage.begin(Change("a", "b", progress = 0.7f))
        stage.begin(Change("b", "c"), fromIncoming = true)
        assertEquals(listOf<String?>("c", "b"), stage.urls("c"))
    }

    @Test
    fun onlyTheRunningChangeCanEndIt() {
        val stage = SongChangeStage()
        val old = Change("a", "b", progress = 0.2f)
        val running = Change("a", "c")
        stage.begin(old)
        stage.begin(running)
        stage.end(old)
        assertTrue(stage.change === running)
        assertEquals(0, stage.visiblePane)
    }

    @Test
    fun theNewPaneMayOnlyBeRepaintedAtOnceWhileItIsOutOfSight() {
        val stage = SongChangeStage()
        val change = Change("a", "b")
        stage.begin(change)
        assertTrue(stage.stillHidden(1))
        assertFalse(stage.stillHidden(0))
        change.progress = 0.5f
        assertFalse(stage.stillHidden(1))
    }

    @Test
    fun theArtworkWaitsForAFollowingBackgroundOnly() {
        val stage = SongChangeStage()
        assertTrue(stage.backgroundReady("b"))
        val ready: (String?) -> Boolean = { it == "a" }
        stage.follow(ready)
        assertFalse(stage.backgroundReady("b"))
        stage.unfollow { true }
        assertFalse(stage.backgroundReady("b"), "someone else leaving changes nothing")
        stage.unfollow(ready)
        assertTrue(stage.backgroundReady("b"))
    }

    @Test
    fun theChangeLayerCoversEveryPixelOfAnOddScreen() {
        assertEquals(IntSize(540, 1170), changeLayerSize(IntSize(1080, 2340)))
        assertEquals(IntSize(541, 1171), changeLayerSize(IntSize(1081, 2341)))
    }

    @Test
    fun theScrimIsNeverMissingWhileOneToneIsKnown() {
        assertEquals(Color.Red, scrimTone(Color.Red, null, 0.9f))
        assertEquals(Color.Blue, scrimTone(null, Color.Blue, 0.1f))
        assertEquals(Color.Red, scrimTone(Color.Red, Color.Blue, 0f))
        assertEquals(Color.Blue, scrimTone(Color.Red, Color.Blue, 1f))
        assertNull(scrimTone(null, null, 0.5f))
    }
}
